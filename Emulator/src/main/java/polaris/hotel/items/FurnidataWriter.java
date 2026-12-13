package polaris.hotel.items;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Comment-preserving, atomic, backed-up writer for furnidata name/description, keyed by
 * classname. Supports single-file and split-tier (writes the tier that currently resolves
 * the classname). Edit-only: refuses classnames absent from the furnidata.
 *
 * <p>Every write first passes a mass-removal guard (see {@link #withRemovalGuard}) and then
 * copies the current file to {@code <file>.bak.<yyyyMMdd-HHmmss-SSS UTC>}; retention keeps the
 * newest {@code backupKeep} backups, legacy {@code .bak.<nanoTime>} ones counted as oldest.
 */
public class FurnidataWriter {

    /** Default tier names in override order (later = higher priority, wins on conflict). */
    private static final List<String> DEFAULT_TIERS = Arrays.asList("core", "custom", "seasonal");

    /** Manifest filenames tried in order (JSONC first, strict JSON second). */
    private static final List<String> MANIFEST_NAMES = Arrays.asList("manifest.jsonc", "manifest.json");

    private final Path source; // file (single) or base dir (split-tier)
    private final boolean directory; // true => split-tier
    private final long maxBytes;
    private final int backupKeep;

    public FurnidataWriter(Path source, boolean directory, long maxBytes, int backupKeep) {
        this.source = source;
        this.directory = directory;
        this.maxBytes = maxBytes;
        this.backupKeep = Math.max(1, backupKeep);
    }

    /** @return true if an entry for classname was found and written. */
    public boolean write(String classname, String name, String description) throws IOException {
        String cn = classname == null ? "" : classname.trim().toLowerCase(java.util.Locale.ROOT);
        if (cn.isEmpty()) return false;
        // A null text is one the caller did not send: that field keeps its value.
        String safeName = name == null ? null : FurnitureTextProvider.sanitize(name);
        String safeDesc = description == null ? null : FurnitureTextProvider.sanitize(description);

        Path target = locateFile(cn);
        if (target == null) return false;

        String raw = Files.readString(target, StandardCharsets.UTF_8);
        String edited = replaceEntryFields(raw, cn, safeName, safeDesc);
        if (edited == null || edited.equals(raw)) {
            // classname not present in this file, or no change
            return edited != null && !edited.equals(raw);
        }
        commit(target, raw, edited);
        return true;
    }

    /**
     * Rewrite structural fields (xdim, ydim, height, canstandon, ...) of an existing entry.
     * Values are raw JSON literals (numbers, booleans) and go in unquoted; a field the entry
     * does not carry is left alone rather than added, so a wall entry never grows an xdim.
     *
     * @return true if the entry was found and at least one field changed.
     */
    public boolean writeStructure(String classname, java.util.Map<String, String> rawValues) throws IOException {
        String cn = classname == null ? "" : classname.trim().toLowerCase(java.util.Locale.ROOT);
        if (cn.isEmpty() || rawValues == null || rawValues.isEmpty()) return false;

        Path target = locateFile(cn);
        if (target == null) return false;

        String raw = Files.readString(target, StandardCharsets.UTF_8);
        String edited = replaceEntryRawFields(raw, cn, rawValues);
        if (edited == null || edited.equals(raw)) return false;
        commit(target, raw, edited);
        return true;
    }

    /** Outcome of a {@link #create} attempt. */
    public enum CreateResult {
        CREATED,
        ALREADY_EXISTS,
        ID_COLLISION,
        NO_TARGET,
        IO_ERROR
    }

    /**
     * Append a brand-new furnidata entry (upsert's "create" half). Refuses if the
     * classname already exists (caller should edit instead) or if {@code id} is
     * already used by a DIFFERENT classname (id collision would break the
     * {@code roomItem.name.<id>} / typeId resolution on the renderer). The complete
     * entry object is built by the caller (see FurnidataEntryBuilder) and inserted
     * right after the opening '[' of the matching section's "furnitype" array.
     *
     * @param classname  new classname (must be absent from furnidata)
     * @param id         furnidata id (= item sprite id); must not collide
     * @param type       FLOOR -> roomitemtypes, WALL -> wallitemtypes
     * @param entryJson the complete entry object as a single-line JSON string
     * @param createTier split-tier only: the tier dir to write into (e.g. "custom"); ignored for single-file
     */
    public CreateResult create(String classname, int id, FurnitureType type, String entryJson, String createTier) {
        String cn = classname == null ? "" : classname.trim().toLowerCase(java.util.Locale.ROOT);
        if (cn.isEmpty() || entryJson == null || entryJson.isBlank()) return CreateResult.NO_TARGET;
        try {
            FurnidataJson.parseObject(entryJson);
        } catch (Exception e) {
            return CreateResult.NO_TARGET;
        }

        // Guard: duplicate classname / id collision (scan the whole source). The classname is looked for in every
        // entry first: an existing entry that shares its id with an earlier one is still an edit, not a collision.
        List<FurnidataEntry> entries = new FurnidataReader(source, maxBytes).read();
        for (FurnidataEntry e : entries) {
            String ecn = e.classname() == null ? "" : e.classname().trim().toLowerCase(java.util.Locale.ROOT);
            if (ecn.equals(cn)) return CreateResult.ALREADY_EXISTS;
        }
        for (FurnidataEntry e : entries) {
            if (e.id() == id) return CreateResult.ID_COLLISION;
        }

        try {
            Path target = resolveCreateTarget(createTier);
            if (target == null) return CreateResult.NO_TARGET;

            String raw = Files.readString(target, StandardCharsets.UTF_8);
            String section = (type == FurnitureType.WALL) ? "wallitemtypes" : "roomitemtypes";
            int open = furnitypeArrayOpenIndex(raw, section);
            if (open < 0) return CreateResult.NO_TARGET; // section/array absent in target file

            String edited = raw.substring(0, open) + "\n" + entryJson + "," + raw.substring(open);
            commit(target, raw, edited);
            return CreateResult.CREATED;
        } catch (IOException e) {
            return CreateResult.IO_ERROR;
        }
    }

    /** Single-file: the source. Split-tier: the create-tier file (created with a shell if absent). */
    private Path resolveCreateTarget(String createTier) throws IOException {
        if (!directory) return FurnidataJson.isSupportedDocument(source) ? source : null;
        String tier = (createTier == null || createTier.isBlank()) ? "custom" : createTier.trim();
        Path base = source.toAbsolutePath().normalize();
        Path tierDir = safeResolve(base, tier);
        if (tierDir == null) return null;
        if (!Files.isDirectory(tierDir)) Files.createDirectories(tierDir);
        for (String fileName : manifestList(tierDir, "files", List.of())) {
            Path f = safeResolve(base, tierDir.resolve(fileName).toString());
            if (f != null && Files.isRegularFile(f) && FurnidataJson.isSupportedDocument(f)) return f;
        }
        Path def = tierDir.resolve("furnidata.jsonc");
        if (!Files.exists(def)) {
            Files.writeString(
                    def,
                    "{\n  \"roomitemtypes\": { \"furnitype\": [\n] },\n  \"wallitemtypes\": { \"furnitype\": [\n] }\n}\n",
                    StandardCharsets.UTF_8);
        }
        return def;
    }

    /** Index just after the '[' that opens {@code <section>.furnitype}, or -1 if absent. String-aware. */
    static int furnitypeArrayOpenIndex(String raw, String section) {
        int s = indexOfKey(raw, section, 0);
        if (s < 0) return -1;
        int ft = indexOfKey(raw, "furnitype", s);
        if (ft < 0) return -1;
        boolean inStr = false;
        char q = 0;
        for (int i = ft; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (inStr) {
                if (c == '\\') i++;
                else if (c == q) inStr = false;
                continue;
            }
            if (c == '"') {
                inStr = true;
                q = c;
            } else if (c == '[') return i + 1;
        }
        return -1;
    }

    /** First occurrence of a double-quoted key at/after {@code from}, or -1. */
    private static int indexOfKey(String raw, String key, int from) {
        return raw.indexOf("\"" + key + "\"", from);
    }

    /** For single-file just returns the file; for split-tier, the tier file that contains cn. */
    private Path locateFile(String cn) throws IOException {
        if (!directory) {
            // confirm existence via the reader (size-guarded, parses the same way)
            return containsClassname(source, cn) ? source : null;
        }
        // split-tier: iterate tiers in OVERRIDE order (later tiers win); pick the last containing cn
        Path winner = null;
        for (Path tierFile : splitTierFilesInOrder()) {
            if (containsClassname(tierFile, cn)) winner = tierFile;
        }
        return winner;
    }

    private boolean containsClassname(Path file, String cn) {
        for (FurnidataEntry e : new FurnidataReader(file, maxBytes).read()) {
            if (e.classname() != null
                    && e.classname().trim().toLowerCase(java.util.Locale.ROOT).equals(cn)) return true;
        }
        return false;
    }

    /**
     * Replace the "name" and "description" string values inside the JSON object that holds
     * "classname": "<cn>". Preserves everything else (comments, ordering, formatting).
     * Handles strict double-quoted JSON keys and values. Returns null if cn is not found.
     */
    static String replaceEntryFields(String raw, String cn, String name, String description) {
        // find the classname value occurrence (case-insensitive on the value)
        Pattern classProp =
                Pattern.compile("\"classname\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*+)\"", Pattern.CASE_INSENSITIVE);
        Matcher m = classProp.matcher(raw);
        int objStart = -1, objEnd = -1;
        while (m.find()) {
            String val = m.group(1).trim().toLowerCase(java.util.Locale.ROOT);
            if (!val.equals(cn)) continue;
            // expand to the enclosing { ... }
            objStart = lastUnbalancedBrace(raw, m.start());
            objEnd = matchingClose(raw, objStart);
            break;
        }
        if (objStart < 0 || objEnd < 0) return null;
        String obj = raw.substring(objStart, objEnd + 1);
        String newObj = name == null ? obj : replaceField(obj, "name", name);
        newObj = description == null ? newObj : replaceField(newObj, "description", description);
        return raw.substring(0, objStart) + newObj + raw.substring(objEnd + 1);
    }

    static String replaceEntryRawFields(String raw, String cn, java.util.Map<String, String> rawValues) {
        int[] bounds = entryBounds(raw, cn);
        if (bounds == null) return null;
        String obj = raw.substring(bounds[0], bounds[1] + 1);
        String newObj = obj;
        for (java.util.Map.Entry<String, String> field : rawValues.entrySet()) {
            newObj = replaceRawField(newObj, field.getKey(), field.getValue());
        }
        return raw.substring(0, bounds[0]) + newObj + raw.substring(bounds[1] + 1);
    }

    /** Start and end offset of the {@code { ... }} object whose classname is {@code cn}, or null. */
    private static int[] entryBounds(String raw, String cn) {
        return entryBounds(maskComments(raw), cn, null);
    }

    /**
     * Same, on a comment-masked document ({@link FurnidataJson#maskComments}), so an entry
     * inside a JSONC comment is never matched; {@code section} (roomitemtypes / wallitemtypes)
     * restricts the search to that section, null searches both.
     */
    private static int[] entryBounds(String scan, String cn, String section) {
        int from = 0;
        int to = scan.length();
        if (section != null) {
            String other = section.equals("wallitemtypes") ? "roomitemtypes" : "wallitemtypes";
            from = scan.indexOf("\"" + section + "\"");
            if (from < 0) return null;
            int otherStart = scan.indexOf("\"" + other + "\"");
            if (otherStart > from) to = otherStart;
        }
        Pattern classProp =
                Pattern.compile("\"classname\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*+)\"", Pattern.CASE_INSENSITIVE);
        Matcher m = classProp.matcher(scan);
        m.region(from, to);
        while (m.find()) {
            String val = m.group(1).trim().toLowerCase(java.util.Locale.ROOT);
            if (!val.equals(cn)) continue;
            int objStart = lastUnbalancedBrace(scan, m.start());
            int objEnd = objStart < 0 ? -1 : matchingClose(scan, objStart);
            return objStart < 0 || objEnd < 0 ? null : new int[] {objStart, objEnd};
        }
        return null;
    }

    /** Replace a number, boolean or null literal in place; the value goes in unquoted. */
    private static String replaceRawField(String obj, String field, String rawValue) {
        Pattern p = Pattern.compile(
                "(\"" + Pattern.quote(field) + "\"\\s*:\\s*)(true|false|null|-?\\d+(?:\\.\\d+)?)(?=\\s*[,}])");
        Matcher m = p.matcher(obj);
        if (!m.find()) return obj;
        return obj.substring(0, m.start()) + m.group(1) + rawValue + obj.substring(m.end());
    }

    private static String replaceField(String obj, String field, String value) {
        Pattern p = Pattern.compile("(\"" + Pattern.quote(field) + "\"\\s*:\\s*)\"((?:[^\"\\\\]|\\\\.)*+)\"");
        Matcher m = p.matcher(obj);
        if (!m.find()) return obj; // field absent → leave object as-is
        String replacement = m.group(1) + '"' + jsonEscape(value) + '"';
        return obj.substring(0, m.start()) + replacement + obj.substring(m.end());
    }

    private static int lastUnbalancedBrace(String s, int from) {
        int depth = 0;
        for (int i = from; i >= 0; i--) {
            char c = s.charAt(i);
            if (c == '}') depth++;
            else if (c == '{') {
                if (depth == 0) return i;
                depth--;
            }
        }
        return -1;
    }

    private static int matchingClose(String s, int open) {
        int depth = 0;
        boolean inStr = false;
        char q = 0;
        for (int i = open; i < s.length(); i++) {
            char c = s.charAt(i);
            if (inStr) {
                if (c == '\\') {
                    i++;
                } else if (c == q) inStr = false;
                continue;
            }
            if (c == '"') {
                inStr = true;
                q = c;
            } else if (c == '{') depth++;
            else if (c == '}') {
                depth--;
                if (depth == 0) return i;
            }
        }
        return -1;
    }

    private static String jsonEscape(String v) {
        StringBuilder b = new StringBuilder(v.length() + 8);
        for (int i = 0; i < v.length(); i++) {
            char c = v.charAt(i);
            if (c == '"' || c == '\\') b.append('\\').append(c);
            else b.append(c);
        }
        return b.toString();
    }

    /**
     * Enumerate every data file reachable from the split-tier base directory, in
     * override order (core → custom → seasonal, or the order declared in the top-level
     * {@code manifest.jsonc} or {@code manifest.json}). Within each tier the manifest's {@code files}
     * array determines the file order.
     *
     * <p>All resolved paths are checked against the normalised base directory via
     * {@link #safeResolve}: any entry that would escape the base is silently skipped.
     *
     * @return ordered list of existing, in-bounds data files (earliest tier first).
     */
    private List<Path> splitTierFilesInOrder() throws IOException {
        Path base = source.toAbsolutePath().normalize();
        List<String> tiers = manifestList(base, "tiers", DEFAULT_TIERS);
        List<Path> result = new ArrayList<>();

        for (String tier : tiers) {
            Path tierDir = safeResolve(base, tier);
            if (tierDir == null || !Files.isDirectory(tierDir)) continue;

            for (String fileName : manifestList(tierDir, "files", List.of())) {
                Path file = safeResolve(base, tierDir.resolve(fileName).toString());
                if (file == null || !Files.isRegularFile(file) || !FurnidataJson.isSupportedDocument(file)) continue;
                result.add(file);
            }
        }
        return result;
    }

    /**
     * Resolve {@code entry} relative to {@code base} and verify the result stays
     * inside {@code base} (path-traversal guard).
     *
     * @param base  the normalised absolute base directory.
     * @param entry a path string (may be relative or absolute, may contain {@code ..}).
     * @return the normalised absolute path if it is inside {@code base}; {@code null} otherwise.
     */
    private static Path safeResolve(Path base, String entry) {
        try {
            Path resolved = base.resolve(entry).toAbsolutePath().normalize();
            return resolved.startsWith(base) ? resolved : null;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Read the {@code key} string-array from the first manifest file found in {@code dir}
     * ({@code manifest.jsonc} then {@code manifest.json}). Falls back to {@code fallback}
     * if no manifest exists or the key is absent/empty.
     */
    private List<String> manifestList(Path dir, String key, List<String> fallback) {
        for (String name : MANIFEST_NAMES) {
            Path m = dir.resolve(name);
            if (!Files.exists(m)) continue;
            try {
                com.google.gson.JsonObject obj = FurnidataJson.parseObject(Files.readString(m, StandardCharsets.UTF_8));
                if (obj.has(key) && obj.get(key).isJsonArray()) {
                    List<String> list = new ArrayList<>();
                    for (com.google.gson.JsonElement el : obj.getAsJsonArray(key)) list.add(el.getAsString());
                    if (!list.isEmpty()) return list;
                }
            } catch (Exception ignored) {
                // bad manifest → fall through to next candidate / fallback
            }
        }
        return fallback;
    }

    // ---- backups -------------------------------------------------------------------------

    /**
     * Backup names carry the wall-clock time of the backup (UTC), so the newest one can be
     * told apart across restarts. The older {@code .bak.<System.nanoTime()>} names restart
     * from a small number at every boot and say nothing about age. A {@code -r} suffix marks
     * the backup a revert took of the file it was about to change.
     */
    private static final DateTimeFormatter BACKUP_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private static final Pattern BACKUP_NAME = Pattern.compile("(\\d{8}-\\d{6}-\\d{3})(?:-(\\d+))?(-r)?");

    private static final Pattern LEGACY_BACKUP_NAME = Pattern.compile("\\d+");

    /** Revert backups are kept apart from the edit history, up to this many (or backupKeep). */
    private static final int REVERT_BACKUP_KEEP = 10;

    /** Copy the current file to a fresh timestamped backup (atomically), then apply retention. */
    private void backup(Path target, boolean revert) throws IOException {
        String base = target.getFileName() + ".bak." + BACKUP_STAMP.format(Instant.now());
        String tag = revert ? "-r" : "";
        Path bak = target.resolveSibling(base + tag);
        for (int seq = 1; Files.exists(bak); seq++) bak = target.resolveSibling(base + "-" + seq + tag);
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp." + System.nanoTime());
        Files.copy(target, tmp, StandardCopyOption.REPLACE_EXISTING);
        moveIntoPlace(tmp, bak);
        pruneBackups(target, bak);
    }

    /**
     * Keep the newest {@code backupKeep} edit backups and the newest revert backups; only names
     * this writer produces (or legacy all-digit ones) are ever deleted, and never the backup
     * that was just written.
     */
    private void pruneBackups(Path target, Path justWritten) throws IOException {
        List<BackupInfo> all = backups(target);
        prune(all.stream().filter(b -> !b.revert()).toList(), backupKeep, justWritten);
        prune(all.stream().filter(BackupInfo::revert).toList(), Math.max(backupKeep, REVERT_BACKUP_KEEP), justWritten);
    }

    private static void prune(List<BackupInfo> newestFirst, int keep, Path justWritten) throws IOException {
        int kept = 0;
        boolean holdsFresh = newestFirst.stream().anyMatch(b -> b.path().equals(justWritten));
        if (holdsFresh) kept++;
        for (BackupInfo b : newestFirst) {
            if (b.path().equals(justWritten)) continue;
            if (kept < keep) {
                kept++;
            } else {
                Files.deleteIfExists(b.path());
            }
        }
    }

    /**
     * Every backup of {@code target}, newest first. Timestamp-named backups are ordered by the
     * time in their name and always rank above legacy all-digit ({@code nanoTime}) ones, which
     * rank by file modification time. Other {@code .bak.*} names are not ours and not listed.
     */
    static List<Path> backupsNewestFirst(Path target) throws IOException {
        return backups(target).stream().map(BackupInfo::path).toList();
    }

    private static List<BackupInfo> backups(Path target) throws IOException {
        String prefix = target.getFileName() + ".bak.";
        Path dir = target.toAbsolutePath().getParent();
        try (var stream = Files.list(dir)) {
            return stream.filter(p -> p.getFileName().toString().startsWith(prefix))
                    .filter(Files::isRegularFile)
                    .map(p -> BackupInfo.of(p, prefix))
                    .filter(java.util.Objects::nonNull)
                    .sorted(Comparator.reverseOrder())
                    .toList();
        }
    }

    private record BackupInfo(Path path, boolean named, boolean revert, long millis, long seq)
            implements Comparable<BackupInfo> {

        /** @return null when the name is not one this writer produces or a legacy one. */
        static BackupInfo of(Path path, String prefix) {
            String suffix = path.getFileName().toString().substring(prefix.length());
            Matcher m = BACKUP_NAME.matcher(suffix);
            if (m.matches()) {
                try {
                    long millis = Instant.from(BACKUP_STAMP.parse(m.group(1))).toEpochMilli();
                    long seq = m.group(2) == null ? 0 : Long.parseLong(m.group(2));
                    return new BackupInfo(path, true, m.group(3) != null, millis, seq);
                } catch (Exception ignored) {
                    return null;
                }
            }
            if (!LEGACY_BACKUP_NAME.matcher(suffix).matches()) return null;
            long mtime;
            try {
                mtime = Files.getLastModifiedTime(path).toMillis();
            } catch (IOException e) {
                mtime = Long.MIN_VALUE;
            }
            return new BackupInfo(path, false, false, mtime, 0);
        }

        @Override
        public int compareTo(BackupInfo o) {
            int c = Boolean.compare(named, o.named);
            if (c == 0) c = Long.compare(millis, o.millis);
            if (c == 0) c = Long.compare(seq, o.seq);
            if (c == 0)
                c = path.getFileName().toString().compareTo(o.path.getFileName().toString());
            return c;
        }
    }

    // ---- writes and the mass-removal guard -------------------------------------------------

    /** Refused because the write would drop or renumber too many entries, or break the document. */
    public static class MassRemovalException extends IOException {
        public MassRemovalException(String message) {
            super(message);
        }
    }

    private int guardMaxRemoved = 50;
    private double guardMaxRemovedPercent = 1.0;
    private boolean guardForce = false;

    /**
     * Configure the guard that refuses a write removing or renumbering more than
     * {@code min(maxRemoved, maxRemovedPercent% of the entries)} classnames (at least one may
     * always change). {@code force} disables the count; a result that does not parse is
     * always refused.
     */
    public FurnidataWriter withRemovalGuard(int maxRemoved, double maxRemovedPercent, boolean force) {
        this.guardMaxRemoved = Math.max(0, maxRemoved);
        this.guardMaxRemovedPercent = Math.max(0.0, maxRemovedPercent);
        this.guardForce = force;
        return this;
    }

    private static int allowedChanges(int total, int maxRemoved, double maxRemovedPercent) {
        int byPercent = (int) Math.floor(total * maxRemovedPercent / 100.0);
        return Math.max(1, Math.min(maxRemoved, byPercent));
    }

    static boolean exceedsRemovalLimit(int before, int after, int maxRemoved, double maxRemovedPercent) {
        int removed = before - after;
        return removed > 0 && removed > allowedChanges(before, maxRemoved, maxRemovedPercent);
    }

    private static List<com.google.gson.JsonArray> furnitypeArrays(com.google.gson.JsonObject root) {
        List<com.google.gson.JsonArray> arrays = new ArrayList<>();
        for (String section : List.of("roomitemtypes", "wallitemtypes")) {
            if (!root.has(section) || !root.get(section).isJsonObject()) continue;
            com.google.gson.JsonObject sec = root.getAsJsonObject(section);
            if (sec.has("furnitype") && sec.get("furnitype").isJsonArray()) arrays.add(sec.getAsJsonArray("furnitype"));
        }
        return arrays;
    }

    /** section:classname -> id of every entry, or null when the document does not parse. */
    private static java.util.Map<String, String> classnameIds(String raw) {
        try {
            com.google.gson.JsonObject root = FurnidataJson.parseObject(raw);
            java.util.Map<String, String> ids = new java.util.HashMap<>();
            int section = 0;
            for (com.google.gson.JsonArray arr : furnitypeArrays(root)) {
                section++;
                for (com.google.gson.JsonElement el : arr) {
                    if (!el.isJsonObject()) continue;
                    com.google.gson.JsonObject o = el.getAsJsonObject();
                    if (!o.has("classname") || !o.get("classname").isJsonPrimitive()) continue;
                    String cn = o.get("classname").getAsString().trim().toLowerCase(java.util.Locale.ROOT);
                    ids.put(section + ":" + cn, o.has("id") ? o.get("id").toString() : "");
                }
            }
            return ids;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Why replacing {@code before} with {@code after} must be refused, or null when it may go
     * ahead: the result does not parse, or more classnames disappear or change id than allowed.
     */
    static String guardViolation(String before, String after, int maxRemoved, double maxRemovedPercent) {
        java.util.Map<String, String> next = classnameIds(after);
        if (next == null) return "the result does not parse";
        java.util.Map<String, String> prev = classnameIds(before);
        if (prev == null) return null; // nothing trustworthy to compare against
        int removed = 0;
        int renumbered = 0;
        for (java.util.Map.Entry<String, String> e : prev.entrySet()) {
            String id = next.get(e.getKey());
            if (id == null) removed++;
            else if (!id.equals(e.getValue())) renumbered++;
        }
        if (removed + renumbered > allowedChanges(prev.size(), maxRemoved, maxRemovedPercent)) {
            return "it would remove " + removed + " and renumber " + renumbered + " of " + prev.size()
                    + " furnidata entries";
        }
        return null;
    }

    private void checkGuard(Path target, String before, String after) throws MassRemovalException {
        String why = guardViolation(
                before,
                after,
                guardForce ? Integer.MAX_VALUE : guardMaxRemoved,
                guardForce ? 100.0 : guardMaxRemovedPercent);
        if (why != null) throw new MassRemovalException("Refusing to write " + target.getFileName() + ": " + why);
    }

    /** Guard, back up the current file, then replace it atomically. */
    private void commit(Path target, String before, String after) throws IOException {
        commit(target, before, after, false);
    }

    private void commit(Path target, String before, String after, boolean revert) throws IOException {
        checkGuard(target, before, after);
        backup(target, revert);
        atomicWrite(target, after);
    }

    private void atomicWrite(Path target, String content) throws IOException {
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp." + System.nanoTime());
        Files.writeString(tmp, content, StandardCharsets.UTF_8);
        moveIntoPlace(tmp, target);
    }

    private static void moveIntoPlace(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    // ---- revert -------------------------------------------------------------------------------

    /** Outcome of {@link #revertEntry}. */
    public enum RevertResult {
        /** The editor's fields were set back to their value in the newest backup where they differed. */
        REVERTED,
        /** The editor created the entry after that backup, so it was removed. */
        REMOVED,
        /** The entry exists but no edit backup holds an older editor value (or it is not the editor's to remove). */
        NOTHING_TO_REVERT,
        /** The backup holds the classname under another id: refused, it would orphan items_base.sprite_id. */
        ID_MISMATCH,
        /** The furnidata does not carry the classname. */
        NOT_FOUND
    }

    /** When the editor last created a furnidata entry for a classname (the audit log). */
    @FunctionalInterface
    public interface CreateLog {
        /** @return epoch seconds of the newest 'create' audit row for the classname, if any. */
        java.util.OptionalLong lastCreatedAt(String classname);
    }

    /** The fields the furni editor writes; a revert restores these and nothing else. */
    private static final List<String> EDITOR_FIELDS =
            List.of("name", "description", "xdim", "ydim", "height", "canstandon", "cansiton", "canlayon");

    /** Same as {@link #revertEntry(String, FurnitureType, CreateLog)} with no section and no removals. */
    public RevertResult revertEntry(String classname) throws IOException {
        return revertEntry(classname, null, null);
    }

    /**
     * Revert ONE entry: set the fields the editor writes (name, description, structure) of the
     * {@code classname} entry back to their value in the newest edit backup where they differ.
     * Only timestamp-named edit backups are used: never a legacy {@code nanoTime} one, never a
     * backup a revert took. The entry is removed only when that backup lacks it and
     * {@code createLog} shows the editor created it after that backup; anything else that
     * lacks it there was added by another tool and stays. Every other entry is left
     * untouched, and the current file is backed up first.
     *
     * @param type which section to look in (FLOOR = roomitemtypes, WALL = wallitemtypes), or null for any
     * @param createLog the editor's 'create' audit rows, or null when unavailable (never removes)
     */
    public RevertResult revertEntry(String classname, FurnitureType type, CreateLog createLog) throws IOException {
        String cn = classname == null ? "" : classname.trim().toLowerCase(java.util.Locale.ROOT);
        if (cn.isEmpty()) return RevertResult.NOT_FOUND;
        String section = type == null ? null : (type == FurnitureType.WALL ? "wallitemtypes" : "roomitemtypes");

        Path file;
        if (!directory) {
            file = FurnidataJson.isSupportedDocument(source) && Files.isRegularFile(source) ? source : null;
        } else {
            file = locateFile(cn);
        }
        if (file == null) return RevertResult.NOT_FOUND;
        return revertEntryInFile(file, cn, section, createLog);
    }

    /**
     * Walks the backups newest first as an undo history. A revert backup where this entry's
     * editor fields changed is an undo already done, and cancels the next older edit backup
     * where they changed; the first edit backup left over is the value to go back to. So a
     * second revert steps further back instead of undoing the first.
     */
    private RevertResult revertEntryInFile(Path file, String cn, String section, CreateLog createLog)
            throws IOException {
        String raw = Files.readString(file, StandardCharsets.UTF_8);
        String scan = maskComments(raw);
        int[] cur = entryBounds(scan, cn, section);
        if (cur == null) return RevertResult.NOT_FOUND;
        java.util.Map<String, String> after = fieldValues(raw, scan, cur);
        int undone = 0;

        for (BackupInfo bak : backups(file)) {
            if (!bak.named()) continue; // legacy nanoTime backups are never a source
            String braw;
            try {
                if (Files.size(bak.path()) > maxBytes) continue;
                braw = Files.readString(bak.path(), StandardCharsets.UTF_8);
            } catch (IOException e) {
                continue;
            }
            if (classnameIds(braw) == null) continue; // unreadable backup: never act on it
            String bscan = maskComments(braw);
            int[] old = entryBounds(bscan, cn, section);
            java.util.Map<String, String> before = old == null ? null : fieldValues(braw, bscan, old);
            boolean changed = !java.util.Objects.equals(before, after);
            after = before;
            if (!changed) continue;
            if (bak.revert()) {
                undone++;
                continue;
            }
            if (undone > 0) {
                undone--;
                continue;
            }

            if (old == null) {
                java.util.OptionalLong created =
                        createLog == null ? java.util.OptionalLong.empty() : createLog.lastCreatedAt(cn);
                if (created.isPresent() && created.getAsLong() >= bak.millis() / 1000L) {
                    commit(file, raw, removeEntry(raw, scan, cur), true);
                    return RevertResult.REMOVED;
                }
                return RevertResult.NOTHING_TO_REVERT;
            }

            int[] curId = fieldTokens(scan, cur, List.of("id")).get("id");
            int[] oldId = fieldTokens(bscan, old, List.of("id")).get("id");
            if (curId != null
                    && oldId != null
                    && !raw.substring(curId[0], curId[1]).equals(braw.substring(oldId[0], oldId[1]))) {
                return RevertResult.ID_MISMATCH;
            }

            java.util.Map<String, int[]> curFields = fieldTokens(scan, cur, EDITOR_FIELDS);
            java.util.Map<String, int[]> oldFields = fieldTokens(bscan, old, EDITOR_FIELDS);
            List<int[]> edits = new ArrayList<>(); // {start, end, oldStart, oldEnd}
            for (java.util.Map.Entry<String, int[]> f : curFields.entrySet()) {
                int[] o = oldFields.get(f.getKey());
                int[] c = f.getValue();
                if (o != null && !raw.substring(c[0], c[1]).equals(braw.substring(o[0], o[1]))) {
                    edits.add(new int[] {c[0], c[1], o[0], o[1]});
                }
            }
            if (edits.isEmpty()) return RevertResult.NOTHING_TO_REVERT; // only fields we cannot restore differ
            edits.sort((a, b) -> Integer.compare(b[0], a[0])); // splice from the end
            StringBuilder out = new StringBuilder(raw);
            for (int[] e : edits) out.replace(e[0], e[1], braw.substring(e[2], e[3]));
            commit(file, raw, out.toString(), true);
            return RevertResult.REVERTED;
        }
        return RevertResult.NOTHING_TO_REVERT;
    }

    /** The editor fields' literal values of the entry at {@code bounds}. */
    private static java.util.Map<String, String> fieldValues(String raw, String scan, int[] bounds) {
        java.util.Map<String, String> values = new java.util.HashMap<>();
        for (java.util.Map.Entry<String, int[]> f :
                fieldTokens(scan, bounds, EDITOR_FIELDS).entrySet()) {
            values.put(f.getKey(), raw.substring(f.getValue()[0], f.getValue()[1]));
        }
        return values;
    }

    private static String maskComments(String raw) {
        try {
            return FurnidataJson.maskComments(raw);
        } catch (Exception e) {
            return raw;
        }
    }

    private static final String VALUE_TOKEN =
            "(\"(?:[^\"\\\\]|\\\\.)*+\"|true|false|null|-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)";

    /** Absolute {start, end} of each field's literal value inside the object at {@code bounds}. */
    private static java.util.Map<String, int[]> fieldTokens(String scan, int[] bounds, List<String> fields) {
        java.util.Map<String, int[]> out = new java.util.LinkedHashMap<>();
        String obj = scan.substring(bounds[0], bounds[1] + 1);
        for (String field : fields) {
            Matcher m = Pattern.compile("\"" + Pattern.quote(field) + "\"\\s*:\\s*" + VALUE_TOKEN)
                    .matcher(obj);
            if (m.find()) out.put(field, new int[] {bounds[0] + m.start(1), bounds[0] + m.end(1)});
        }
        return out;
    }

    /** Remove the object at {@code bounds} together with one separating comma. */
    private static String removeEntry(String raw, String scan, int[] bounds) {
        int start = bounds[0];
        int end = bounds[1] + 1;
        int after = end;
        while (after < scan.length() && Character.isWhitespace(scan.charAt(after))) after++;
        if (after < scan.length() && scan.charAt(after) == ',') {
            end = after + 1;
            // drop the indentation and line break in front of the removed entry
            int lead = start;
            while (lead > 0 && (raw.charAt(lead - 1) == ' ' || raw.charAt(lead - 1) == '\t')) lead--;
            if (lead > 0 && raw.charAt(lead - 1) == '\n') {
                lead--;
                if (lead > 0 && raw.charAt(lead - 1) == '\r') lead--;
            }
            start = lead;
        } else {
            int before = start - 1;
            while (before >= 0 && Character.isWhitespace(scan.charAt(before))) before--;
            if (before >= 0 && scan.charAt(before) == ',') start = before;
        }
        return raw.substring(0, start) + raw.substring(end);
    }

    /**
     * Restore the WHOLE newest backup over the current file (every tier for split-tier).
     *
     * @deprecated replaces every entry, not just one; the furni editor uses {@link #revertEntry}.
     *     Kept for plugin compatibility; it now backs up first and is subject to the mass-removal
     *     guard.
     * @return true if restored.
     */
    @Deprecated
    public boolean revertLastBackup() throws IOException {
        if (directory) return revertSplitTier();
        return revertFile(source);
    }

    private boolean revertFile(Path target) throws IOException {
        Path latest = backups(target).stream()
                .filter(b -> !b.revert())
                .map(BackupInfo::path)
                .findFirst()
                .orElse(null);
        if (latest == null) return false;
        String current = Files.readString(target, StandardCharsets.UTF_8);
        commit(target, current, Files.readString(latest, StandardCharsets.UTF_8), true);
        return true;
    }

    private boolean revertSplitTier() throws IOException {
        boolean any = false;
        for (Path f : splitTierFilesInOrder()) any |= revertFile(f);
        return any;
    }
}
