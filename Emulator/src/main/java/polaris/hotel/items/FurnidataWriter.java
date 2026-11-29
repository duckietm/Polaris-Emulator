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
        String safeName = FurnitureTextProvider.sanitize(name);
        String safeDesc = FurnitureTextProvider.sanitize(description);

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

        // Guard: duplicate classname / id collision (scan the whole source).
        for (FurnidataEntry e : new FurnidataReader(source, maxBytes).read()) {
            String ecn = e.classname() == null ? "" : e.classname().trim().toLowerCase(java.util.Locale.ROOT);
            if (ecn.equals(cn)) return CreateResult.ALREADY_EXISTS;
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
        String newObj = replaceField(obj, "name", name);
        newObj = replaceField(newObj, "description", description);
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
        Pattern classProp =
                Pattern.compile("\"classname\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*+)\"", Pattern.CASE_INSENSITIVE);
        Matcher m = classProp.matcher(raw);
        while (m.find()) {
            String val = m.group(1).trim().toLowerCase(java.util.Locale.ROOT);
            if (!val.equals(cn)) continue;
            int objStart = lastUnbalancedBrace(raw, m.start());
            int objEnd = objStart < 0 ? -1 : matchingClose(raw, objStart);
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
     * from a small number at every boot and say nothing about age.
     */
    private static final DateTimeFormatter BACKUP_STAMP =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private static final Pattern BACKUP_NAME = Pattern.compile("(\\d{8}-\\d{6}-\\d{3})(?:-(\\d+))?");

    /** Copy the current file to a fresh timestamped backup (atomically), then apply retention. */
    private void backup(Path target) throws IOException {
        String base = target.getFileName() + ".bak." + BACKUP_STAMP.format(Instant.now());
        Path bak = target.resolveSibling(base);
        for (int seq = 1; Files.exists(bak); seq++) bak = target.resolveSibling(base + "-" + seq);
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp." + System.nanoTime());
        Files.copy(target, tmp, StandardCopyOption.REPLACE_EXISTING);
        moveIntoPlace(tmp, bak);
        pruneBackups(target);
    }

    private void pruneBackups(Path target) throws IOException {
        List<Path> baks = backupsNewestFirst(target);
        for (int i = backupKeep; i < baks.size(); i++) Files.deleteIfExists(baks.get(i));
    }

    /**
     * Every backup of {@code target}, newest first. Timestamp-named backups are ordered by the
     * time in their name and always rank above legacy ones; legacy ({@code nanoTime}) and
     * otherwise unparsable names rank by file modification time.
     */
    static List<Path> backupsNewestFirst(Path target) throws IOException {
        String prefix = target.getFileName() + ".bak.";
        Path dir = target.toAbsolutePath().getParent();
        try (var stream = Files.list(dir)) {
            return stream.filter(p -> p.getFileName().toString().startsWith(prefix))
                    .filter(Files::isRegularFile)
                    .map(p -> new BackupKey(p, prefix))
                    .sorted(Comparator.reverseOrder())
                    .map(BackupKey::path)
                    .toList();
        }
    }

    private record BackupKey(Path path, boolean named, long millis, long seq) implements Comparable<BackupKey> {
        BackupKey(Path path, String prefix) {
            this(path, parse(path, prefix));
        }

        private BackupKey(Path path, long[] parsed) {
            this(path, parsed[0] == 1, parsed[1], parsed[2]);
        }

        private static long[] parse(Path path, String prefix) {
            String suffix = path.getFileName().toString().substring(prefix.length());
            Matcher m = BACKUP_NAME.matcher(suffix);
            if (m.matches()) {
                try {
                    long millis = Instant.from(BACKUP_STAMP.parse(m.group(1))).toEpochMilli();
                    long seq = m.group(2) == null ? 0 : Long.parseLong(m.group(2));
                    return new long[] {1, millis, seq};
                } catch (Exception ignored) {
                    // fall through to the modification time
                }
            }
            long mtime;
            try {
                mtime = Files.getLastModifiedTime(path).toMillis();
            } catch (IOException e) {
                mtime = Long.MIN_VALUE;
            }
            return new long[] {0, mtime, 0};
        }

        @Override
        public int compareTo(BackupKey o) {
            int c = Boolean.compare(named, o.named);
            if (c == 0) c = Long.compare(millis, o.millis);
            if (c == 0) c = Long.compare(seq, o.seq);
            if (c == 0)
                c = path.getFileName().toString().compareTo(o.path.getFileName().toString());
            return c;
        }
    }

    // ---- writes and the mass-removal guard -------------------------------------------------

    /** Refused because the write would drop too many furnidata entries (or break the document). */
    public static class MassRemovalException extends IOException {
        public MassRemovalException(String message) {
            super(message);
        }
    }

    private int guardMaxRemoved = 50;
    private double guardMaxRemovedPercent = 1.0;
    private boolean guardForce = false;

    /**
     * Configure the guard that refuses a write removing more than
     * {@code min(maxRemoved, maxRemovedPercent% of the entries)} entries (at least one entry may
     * always go). {@code force} disables it.
     */
    public FurnidataWriter withRemovalGuard(int maxRemoved, double maxRemovedPercent, boolean force) {
        this.guardMaxRemoved = Math.max(0, maxRemoved);
        this.guardMaxRemovedPercent = Math.max(0.0, maxRemovedPercent);
        this.guardForce = force;
        return this;
    }

    static boolean exceedsRemovalLimit(int before, int after, int maxRemoved, double maxRemovedPercent) {
        int removed = before - after;
        if (removed <= 0) return false;
        int byPercent = (int) Math.floor(before * maxRemovedPercent / 100.0);
        int allowed = Math.max(1, Math.min(maxRemoved, byPercent));
        return removed > allowed;
    }

    /** Number of floor + wall entries, or -1 when the document does not parse. */
    static int entryCount(String raw) {
        try {
            com.google.gson.JsonObject root = FurnidataJson.parseObject(raw);
            int n = 0;
            for (String section : List.of("roomitemtypes", "wallitemtypes")) {
                if (!root.has(section) || !root.get(section).isJsonObject()) continue;
                com.google.gson.JsonObject sec = root.getAsJsonObject(section);
                if (sec.has("furnitype") && sec.get("furnitype").isJsonArray()) {
                    n += sec.getAsJsonArray("furnitype").size();
                }
            }
            return n;
        } catch (Exception e) {
            return -1;
        }
    }

    private void checkGuard(Path target, String before, String after) throws MassRemovalException {
        if (guardForce) return;
        int oldCount = entryCount(before);
        if (oldCount < 0) return; // the current file is not ours to judge
        int newCount = entryCount(after);
        if (newCount < 0) {
            throw new MassRemovalException("Refusing to write " + target.getFileName() + ": the result does not parse");
        }
        if (exceedsRemovalLimit(oldCount, newCount, guardMaxRemoved, guardMaxRemovedPercent)) {
            throw new MassRemovalException("Refusing to write " + target.getFileName() + ": it would remove "
                    + (oldCount - newCount) + " of " + oldCount + " furnidata entries");
        }
    }

    /** Guard, back up the current file, then replace it atomically. */
    private void commit(Path target, String before, String after) throws IOException {
        checkGuard(target, before, after);
        backup(target);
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
        /** The entry was set back to its value in the newest backup where it differed. */
        REVERTED,
        /** The entry was absent from that backup (the editor created it) and was removed. */
        REMOVED,
        /** The entry exists but no backup holds a different value. */
        NOTHING_TO_REVERT,
        /** Neither the furnidata nor any backup carries the classname. */
        NOT_FOUND
    }

    /**
     * Revert ONE entry: set the entry for {@code classname} (floor or wall) back to its value in
     * the newest backup where it differs from the current one, or remove it when that backup
     * does not carry it. Every other entry is left untouched, and the current file is backed up
     * before the write.
     */
    public RevertResult revertEntry(String classname) throws IOException {
        String cn = classname == null ? "" : classname.trim().toLowerCase(java.util.Locale.ROOT);
        if (cn.isEmpty()) return RevertResult.NOT_FOUND;

        List<Path> candidates = new ArrayList<>();
        if (!directory) {
            if (FurnidataJson.isSupportedDocument(source) && Files.isRegularFile(source)) candidates.add(source);
        } else {
            Path winner = locateFile(cn);
            if (winner != null) {
                candidates.add(winner);
            } else {
                List<Path> tiers = new ArrayList<>(splitTierFilesInOrder());
                java.util.Collections.reverse(tiers);
                candidates.addAll(tiers);
            }
        }

        RevertResult result = RevertResult.NOT_FOUND;
        for (Path file : candidates) {
            RevertResult r = revertEntryInFile(file, cn);
            if (r == RevertResult.REVERTED || r == RevertResult.REMOVED) return r;
            if (r == RevertResult.NOTHING_TO_REVERT) result = r;
        }
        return result;
    }

    private RevertResult revertEntryInFile(Path file, String cn) throws IOException {
        String raw = Files.readString(file, StandardCharsets.UTF_8);
        int[] cur = entryBounds(raw, cn);
        com.google.gson.JsonElement curValue = cur == null ? null : entryValue(raw, cur);

        for (Path bak : backupsNewestFirst(file)) {
            String braw;
            try {
                if (Files.size(bak) > maxBytes) continue;
                braw = Files.readString(bak, StandardCharsets.UTF_8);
            } catch (IOException e) {
                continue;
            }
            if (entryCount(braw) < 0) continue; // unreadable backup: never act on it
            int[] old = entryBounds(braw, cn);
            com.google.gson.JsonElement oldValue = old == null ? null : entryValue(braw, old);
            if (java.util.Objects.equals(curValue, oldValue)) continue;

            if (old == null) {
                commit(file, raw, removeEntry(raw, cur));
                return RevertResult.REMOVED;
            }
            String oldText = braw.substring(old[0], old[1] + 1);
            if (cur == null) {
                String edited = insertEntry(raw, sectionAt(braw, old[0]), oldText);
                if (edited == null) continue;
                commit(file, raw, edited);
                return RevertResult.REVERTED;
            }
            commit(file, raw, raw.substring(0, cur[0]) + oldText + raw.substring(cur[1] + 1));
            return RevertResult.REVERTED;
        }
        return cur == null ? RevertResult.NOT_FOUND : RevertResult.NOTHING_TO_REVERT;
    }

    private static com.google.gson.JsonElement entryValue(String raw, int[] bounds) {
        String text = raw.substring(bounds[0], bounds[1] + 1);
        try {
            return FurnidataJson.parseObject(text);
        } catch (Exception e) {
            return new com.google.gson.JsonPrimitive(text.strip());
        }
    }

    /** Which section ({@code roomitemtypes} / {@code wallitemtypes}) holds the offset. */
    private static String sectionAt(String raw, int offset) {
        int room = raw.lastIndexOf("\"roomitemtypes\"", offset);
        int wall = raw.lastIndexOf("\"wallitemtypes\"", offset);
        return wall > room ? "wallitemtypes" : "roomitemtypes";
    }

    private static String insertEntry(String raw, String section, String entryText) {
        int open = furnitypeArrayOpenIndex(raw, section);
        if (open < 0) return null;
        int next = open;
        while (next < raw.length() && Character.isWhitespace(raw.charAt(next))) next++;
        boolean empty = next < raw.length() && raw.charAt(next) == ']';
        return raw.substring(0, open) + "\n" + entryText + (empty ? "" : ",") + raw.substring(open);
    }

    /** Remove the object at {@code bounds} together with one separating comma. */
    static String removeEntry(String raw, int[] bounds) {
        int start = bounds[0];
        int end = bounds[1] + 1;
        int after = end;
        while (after < raw.length() && Character.isWhitespace(raw.charAt(after))) after++;
        if (after < raw.length() && raw.charAt(after) == ',') {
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
            while (before >= 0 && Character.isWhitespace(raw.charAt(before))) before--;
            if (before >= 0 && raw.charAt(before) == ',') start = before;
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
        List<Path> baks = backupsNewestFirst(target);
        if (baks.isEmpty()) return false;
        String current = Files.readString(target, StandardCharsets.UTF_8);
        commit(target, current, Files.readString(baks.get(0), StandardCharsets.UTF_8));
        return true;
    }

    private boolean revertSplitTier() throws IOException {
        boolean any = false;
        for (Path f : splitTierFilesInOrder()) any |= revertFile(f);
        return any;
    }
}
