package polaris.hotel.soundboard;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Brings the soundboard in line with a folder of clips: each new clip gets a clean file name, an entry in the
 * asset manifest (SoundData.json) and a pad in the catalog. Clips, entries and pads that already exist are left
 * as they are, so running it twice changes nothing the second time.
 */
public final class SoundboardFolderSync {
    public static final List<String> AUDIO_EXTENSIONS = List.of("mp3", "ogg", "wav", "m4a");
    static final List<String> TONES = List.of("blue", "green", "gold", "purple");

    private static final int MAX_NAME_LENGTH = 64;
    private static final Pattern LEADING_NUMBER = Pattern.compile("^[0-9]{6,}[\\s_.-]*");
    private static final Pattern NOT_CLASSNAME = Pattern.compile("[^a-z0-9]+");
    private static final Pattern MARKS = Pattern.compile("\\p{M}+");
    private static final Pattern SEPARATORS = Pattern.compile("[\\s_-]+");

    /** Adds one pad to the catalog; false stops the run (the catalog is full or the database refused). */
    public interface PadWriter {
        boolean add(String classname, String name);

        /**
         * What adding one pad came to. A writer that can tell a refusal of this one pad (a name or a rank the catalog
         * does not take) from one that stops every pad after it overrides this, so one bad clip does not hold back the
         * rest of the folder.
         */
        default PadOutcome write(String classname, String name) {
            return add(classname, name) ? PadOutcome.ADDED : PadOutcome.STOP;
        }
    }

    /** The answer of {@link PadWriter#write}: the pad was added, this pad alone was refused, or no pad can be added. */
    public enum PadOutcome {
        ADDED,
        SKIPPED,
        STOP
    }

    public record Report(
            List<String> renamed,
            List<String> addedToManifest,
            List<String> addedToCatalog,
            int unchanged,
            boolean catalogStopped) {}

    private SoundboardFolderSync() {}

    public static Report run(
            Path soundsFolder, Path manifestFile, String category, Predicate<String> inCatalog, PadWriter padWriter)
            throws IOException {
        if (!Files.isDirectory(soundsFolder)) {
            throw new IOException("Not a folder: " + soundsFolder);
        }

        JsonObject manifest = readManifest(manifestFile);
        JsonArray entries =
                manifest.has("soundboard") && manifest.get("soundboard").isJsonArray()
                        ? manifest.getAsJsonArray("soundboard")
                        : new JsonArray();
        manifest.add("soundboard", entries);

        Set<String> manifestClassnames = new HashSet<>();
        Set<String> manifestFiles = new HashSet<>();
        for (JsonElement element : entries) {
            if (!element.isJsonObject()) continue;
            JsonObject entry = element.getAsJsonObject();
            if (entry.has("classname"))
                manifestClassnames.add(entry.get("classname").getAsString().toLowerCase(Locale.ROOT));
            if (entry.has("file"))
                manifestFiles.add(entry.get("file").getAsString().toLowerCase(Locale.ROOT));
        }

        String entryCategory = resolveCategory(manifest, category);
        List<String> renamed = new ArrayList<>();
        List<String> addedToManifest = new ArrayList<>();
        List<String> addedToCatalog = new ArrayList<>();
        int unchanged = 0;
        boolean catalogStopped = false;

        for (Path clip : listClips(soundsFolder)) {
            String fileName = clip.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            String stem = fileName.substring(0, dot);
            String extension = fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
            String displayName = displayName(stem);

            String classname;
            boolean changed = false;
            if (manifestFiles.contains(fileName.toLowerCase(Locale.ROOT))) {
                classname = classnameForFile(entries, fileName);
            } else {
                classname =
                        uniqueClassname(cleanClassname(stem), manifestClassnames, soundsFolder, extension, fileName);
                String file = classname + "." + extension;
                if (!file.equals(fileName)) {
                    Files.move(clip, soundsFolder.resolve(file));
                    renamed.add(fileName + " -> " + file);
                }

                entries.add(newEntry(
                        classname,
                        displayName,
                        file,
                        entryCategory,
                        TONES.get(Math.floorMod(classname.hashCode(), TONES.size()))));
                manifestClassnames.add(classname);
                manifestFiles.add(file);
                addedToManifest.add(classname);
                changed = true;
            }

            if (classname != null && !catalogStopped && !inCatalog.test(classname)) {
                PadOutcome outcome = padWriter.write(classname, displayName);
                if (outcome == PadOutcome.ADDED) {
                    addedToCatalog.add(classname);
                    changed = true;
                } else if (outcome == PadOutcome.STOP) {
                    catalogStopped = true;
                }
            }

            if (!changed) unchanged++;
        }

        if (!addedToManifest.isEmpty()) {
            writeManifest(manifestFile, manifest);
        }

        return new Report(
                List.copyOf(renamed),
                List.copyOf(addedToManifest),
                List.copyOf(addedToCatalog),
                unchanged,
                catalogStopped);
    }

    /** "1724102662Annamo bène.MP3" stem -> "annamo_bene": no upload number, accents, spaces or capitals. */
    static String cleanClassname(String stem) {
        String withoutNumber = LEADING_NUMBER.matcher(stem.trim()).replaceFirst("");
        if (withoutNumber.isBlank()) withoutNumber = stem;
        String plain = MARKS.matcher(Normalizer.normalize(withoutNumber, Normalizer.Form.NFD))
                .replaceAll("");
        String classname = NOT_CLASSNAME
                .matcher(plain.toLowerCase(Locale.ROOT))
                .replaceAll("_")
                .replaceAll("^_+|_+$", "");
        if (classname.isEmpty()) classname = "sound";
        return classname.length() > MAX_NAME_LENGTH - 4 ? classname.substring(0, MAX_NAME_LENGTH - 4) : classname;
    }

    /** "1724102662annamo_bene" -> "Annamo bene". */
    static String displayName(String stem) {
        String withoutNumber = LEADING_NUMBER.matcher(stem.trim()).replaceFirst("");
        if (withoutNumber.isBlank()) withoutNumber = stem.trim();
        String spaced = SEPARATORS.matcher(withoutNumber).replaceAll(" ").trim();
        if (spaced.isEmpty()) return "Sound";
        String name = Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
        return name.length() > MAX_NAME_LENGTH
                ? name.substring(0, MAX_NAME_LENGTH).trim()
                : name;
    }

    private static String uniqueClassname(
            String base, Set<String> taken, Path folder, String extension, String currentName) throws IOException {
        String candidate = base;
        for (int suffix = 2; isTaken(candidate, taken, folder, extension, currentName); suffix++) {
            candidate = base + "_" + suffix;
        }
        return candidate;
    }

    private static boolean isTaken(
            String classname, Set<String> taken, Path folder, String extension, String currentName) throws IOException {
        if (taken.contains(classname)) return true;
        String file = classname + "." + extension;
        if (file.equals(currentName)) return false;
        Path target = folder.resolve(file);
        if (!Files.exists(target, LinkOption.NOFOLLOW_LINKS)) return false;
        // A case-insensitive file system reports "ciao.mp3" as existing when only "Ciao.mp3" is there.
        return !Files.isSameFile(target, folder.resolve(currentName));
    }

    private static String classnameForFile(JsonArray entries, String fileName) {
        for (JsonElement element : entries) {
            if (!element.isJsonObject()) continue;
            JsonObject entry = element.getAsJsonObject();
            if (entry.has("file")
                    && entry.get("file").getAsString().equalsIgnoreCase(fileName)
                    && entry.has("classname")) {
                String classname = entry.get("classname").getAsString().trim().toLowerCase(Locale.ROOT);
                return SoundboardClassnamePolicy.isAllowed(classname) ? classname : null;
            }
        }
        return null;
    }

    private static List<Path> listClips(Path folder) throws IOException {
        TreeMap<String, Path> clips = new TreeMap<>();
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
            for (Path path : stream) {
                String name = path.getFileName().toString();
                int dot = name.lastIndexOf('.');
                if (dot <= 0 || !Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS)) continue;
                if (AUDIO_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT))) clips.put(name, path);
            }
        }
        return List.copyOf(clips.values());
    }

    private static String resolveCategory(JsonObject manifest, String category) {
        if (category != null && !category.isBlank()) return category.trim();
        if (manifest.has("categories") && manifest.get("categories").isJsonArray()) {
            for (JsonElement element : manifest.getAsJsonArray("categories")) {
                if (element.isJsonObject() && element.getAsJsonObject().has("id")) {
                    return element.getAsJsonObject().get("id").getAsString();
                }
            }
        }
        return "";
    }

    private static JsonObject newEntry(String classname, String name, String file, String category, String tone) {
        JsonObject entry = new JsonObject();
        entry.addProperty("classname", classname);
        entry.addProperty("name", name);
        entry.addProperty("file", file);
        if (!category.isEmpty()) entry.addProperty("category", category);
        entry.addProperty("tone", tone);
        JsonArray keywords = new JsonArray();
        for (String word : SEPARATORS.split(name.toLowerCase(Locale.ROOT))) {
            if (!word.isBlank() && !keywords.contains(new JsonPrimitive(word))) keywords.add(word);
        }
        entry.add("keywords", keywords);
        return entry;
    }

    private static JsonObject readManifest(Path manifestFile) throws IOException {
        if (!Files.exists(manifestFile)) {
            JsonObject empty = new JsonObject();
            empty.add("categories", new JsonArray());
            return empty;
        }
        String text = Files.readString(manifestFile, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) text = text.substring(1);
        JsonElement parsed = JsonParser.parseString(text);
        if (!parsed.isJsonObject()) throw new IOException("The sound manifest is not a JSON object: " + manifestFile);
        return parsed.getAsJsonObject();
    }

    /** Writes next to the old file and swaps it in, keeping the old one as .bak and its line endings. */
    private static void writeManifest(Path manifestFile, JsonObject manifest) throws IOException {
        String lineSeparator = "\n";
        if (Files.exists(manifestFile)) {
            if (Files.readString(manifestFile, StandardCharsets.UTF_8).contains("\r\n")) lineSeparator = "\r\n";
            Files.copy(
                    manifestFile,
                    manifestFile.resolveSibling(manifestFile.getFileName() + ".bak"),
                    StandardCopyOption.REPLACE_EXISTING);
        }

        StringWriter buffer = new StringWriter();
        try (JsonWriter writer = new JsonWriter(buffer)) {
            writer.setIndent("    ");
            writer.setHtmlSafe(false);
            new GsonBuilder().disableHtmlEscaping().create().toJson(manifest, writer);
        }
        String text = buffer.toString().replace("\n", lineSeparator) + lineSeparator;

        Path temporary = manifestFile.resolveSibling(manifestFile.getFileName() + ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        Files.move(temporary, manifestFile, StandardCopyOption.REPLACE_EXISTING);
    }
}
