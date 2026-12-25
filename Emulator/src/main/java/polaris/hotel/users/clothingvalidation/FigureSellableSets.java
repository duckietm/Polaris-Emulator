package polaris.hotel.users.clothingvalidation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.items.FurnidataJson;
import polaris.hotel.items.FurnidataSourceResolver;

/**
 * Which figure sets the hotel's own FigureData.json gives away: every set whose {@code sellable} is off. It is the file
 * the client's avatar editor reads, and the editor offers those sets to everyone, whatever clothing furni also unlocks
 * them. Without the file nothing is known to be free. A changed file is read again the next time a set is asked for.
 * The same file says which sets and colours are for Habbo Club members ({@code club} above 0).
 */
public final class FigureSellableSets {
    private static final Logger LOGGER = LoggerFactory.getLogger(FigureSellableSets.class);
    private static final List<String> FILE_NAMES =
            List.of("FigureData.json", "FigureData.jsonc", "figuredata.json", "figuredata.jsonc");
    private static final long MAX_BYTES = 64L * 1024 * 1024;

    private record Loaded(Path source, long modified, long size, IntOpenHashSet freeSets, ClubParts clubParts) {}

    /** The Habbo Club sets, and the Habbo Club colours of every set type (from its palette). */
    record ClubParts(IntOpenHashSet sets, Map<String, IntOpenHashSet> colorsByType) {}

    private static final ClubParts NO_CLUB_PARTS = new ClubParts(new IntOpenHashSet(), Map.of());

    private static final Loaded NOTHING = new Loaded(null, 0L, 0L, new IntOpenHashSet(), NO_CLUB_PARTS);

    private volatile Loaded loaded = NOTHING;

    /**
     * Finds and reads the figuredata.
     *
     * @param configured {@code items.figuredata.path}: a file or http(s) URL, or empty to look beside the furnidata
     * @param furnidataSetting {@code items.furnidata.path}, for a furnidata that is downloaded from a URL
     * @param furnidata the furnidata file or folder in use, or null
     */
    public synchronized void load(String configured, String furnidataSetting, Path furnidata) {
        Path source = locate(configured, furnidataSetting, furnidata);
        if (source == null) {
            this.loaded = NOTHING;
            LOGGER.warn(
                    "Figure Sets -> no FigureData.json found: clothing that a clothing furni unlocks has to be owned,"
                            + " also where the client offers it to everyone. Set items.figuredata.path to the client's FigureData.json.");
            return;
        }
        this.read(source);
    }

    /** Whether the figuredata knows this set and does not sell it. */
    public boolean isFree(int setId) {
        Loaded current = this.loaded;
        if (current.source() == null) return false;
        if (hasChanged(current)) current = this.reread();
        return current.freeSets().contains(setId);
    }

    /** Whether the look has a set or a colour the figuredata keeps for Habbo Club members. */
    public boolean needsClub(String look) {
        Loaded current = this.loaded;
        if (current.source() == null || look == null) return false;
        if (hasChanged(current)) current = this.reread();
        return needsClub(look, current.clubParts());
    }

    static boolean needsClub(String look, ClubParts clubParts) {
        for (String part : look.split("\\.")) {
            String[] fields = part.split("-");
            IntOpenHashSet clubColors = clubParts.colorsByType().get(fields[0]);
            for (int index = 1; index < fields.length; index++) {
                IntOpenHashSet clubIds = index == 1 ? clubParts.sets() : clubColors;
                if (clubIds == null) break;
                try {
                    if (clubIds.contains(Integer.parseInt(fields[index]))) return true;
                } catch (NumberFormatException _) {
                    break;
                }
            }
        }
        return false;
    }

    private synchronized Loaded reread() {
        // Another player's save may have read it while this one waited.
        if (hasChanged(this.loaded)) this.read(this.loaded.source());
        return this.loaded;
    }

    private void read(Path source) {
        IntOpenHashSet freeSets = this.loaded.freeSets();
        ClubParts clubParts = this.loaded.clubParts();
        long modified = 0L;
        long size = 0L;
        try {
            modified = Files.getLastModifiedTime(source).toMillis();
            size = Files.size(source);
            if (size > MAX_BYTES) throw new IOException("larger than " + MAX_BYTES + " bytes");
            JsonObject figureData = FurnidataJson.parseObject(Files.readString(source, StandardCharsets.UTF_8));
            freeSets = freeSetsOf(figureData);
            clubParts = clubPartsOf(figureData);
            LOGGER.info("Figure Sets -> Loaded! ({} sets free to wear, source: {})", freeSets.size(), source);
        } catch (IOException | RuntimeException e) {
            // A half-written or broken file keeps what was known; it is tried again once it changes.
            LOGGER.warn("Figure Sets -> could not read {}: {}", source, e.getMessage());
        }
        this.loaded = new Loaded(source, modified, size, freeSets, clubParts);
    }

    private static boolean hasChanged(Loaded current) {
        try {
            return current.source() != null
                    && (Files.getLastModifiedTime(current.source()).toMillis() != current.modified()
                            || Files.size(current.source()) != current.size());
        } catch (IOException _) {
            return false;
        }
    }

    static IntOpenHashSet freeSetsOf(JsonObject figureData) {
        IntOpenHashSet free = new IntOpenHashSet();
        IntOpenHashSet sold = new IntOpenHashSet();

        for (JsonElement type : arrayOf(figureData, "setTypes")) {
            if (!type.isJsonObject()) continue;
            for (JsonElement element : arrayOf(type.getAsJsonObject(), "sets")) {
                if (!element.isJsonObject()) continue;
                JsonObject set = element.getAsJsonObject();
                JsonElement id = set.get("id");
                if (id == null || !id.isJsonPrimitive()) continue;
                try {
                    (isOn(set.get("sellable")) ? sold : free).add(id.getAsInt());
                } catch (NumberFormatException _) {
                    // a set without a number cannot be worn
                }
            }
        }

        free.removeAll(sold);
        return free;
    }

    static ClubParts clubPartsOf(JsonObject figureData) {
        IntOpenHashSet sets = new IntOpenHashSet();
        Map<Integer, IntOpenHashSet> colorsByPalette = new HashMap<>();
        Map<String, IntOpenHashSet> colorsByType = new HashMap<>();

        for (JsonElement element : arrayOf(figureData, "palettes")) {
            if (!element.isJsonObject()) continue;
            JsonObject palette = element.getAsJsonObject();
            IntOpenHashSet colors = new IntOpenHashSet();
            addClubIds(arrayOf(palette, "colors"), colors);
            colorsByPalette.put(intOf(palette.get("id")), colors);
        }

        for (JsonElement element : arrayOf(figureData, "setTypes")) {
            if (!element.isJsonObject()) continue;
            JsonObject type = element.getAsJsonObject();
            addClubIds(arrayOf(type, "sets"), sets);
            JsonElement name = type.get("type");
            IntOpenHashSet colors = colorsByPalette.get(intOf(type.get("paletteId")));
            if (name != null && name.isJsonPrimitive() && colors != null) colorsByType.put(name.getAsString(), colors);
        }

        return new ClubParts(sets, colorsByType);
    }

    private static void addClubIds(JsonArray entries, IntOpenHashSet ids) {
        for (JsonElement entry : entries) {
            if (!entry.isJsonObject()) continue;
            JsonObject values = entry.getAsJsonObject();
            int id = intOf(values.get("id"));
            if (id >= 0 && intOf(values.get("club")) > 0) ids.add(id);
        }
    }

    private static int intOf(JsonElement value) {
        if (value == null || !value.isJsonPrimitive()) return -1;
        try {
            return value.getAsInt();
        } catch (NumberFormatException _) {
            return -1;
        }
    }

    private static JsonArray arrayOf(JsonObject parent, String key) {
        JsonElement value = parent.get(key);
        return value != null && value.isJsonArray() ? value.getAsJsonArray() : new JsonArray();
    }

    /** {@code true}, {@code 1} or {@code "1"}; a missing flag is off, as in the client. */
    private static boolean isOn(JsonElement flag) {
        if (flag == null || !flag.isJsonPrimitive()) return false;
        String value = flag.getAsString().trim().toLowerCase(Locale.ROOT);
        return value.equals("true") || value.equals("1");
    }

    static Path locate(String configured, String furnidataSetting, Path furnidata) {
        if (configured != null && !configured.isBlank()) return resolve(configured.trim());

        if (furnidata != null) {
            Path folder = furnidata.toAbsolutePath().getParent();
            Path found = Files.isDirectory(furnidata) ? findIn(furnidata) : null;
            if (found == null && folder != null) found = findIn(folder);
            if (found != null) return found;
        }

        return isUrl(furnidataSetting) ? resolve(besideUrl(furnidataSetting.trim())) : null;
    }

    static String besideUrl(String furnidataUrl) {
        return URI.create(furnidataUrl).resolve(FILE_NAMES.get(0)).toString();
    }

    private static Path findIn(Path folder) {
        for (String name : FILE_NAMES) {
            Path file = folder.resolve(name);
            if (Files.isRegularFile(file)) return file;
        }
        return null;
    }

    private static Path resolve(String location) {
        if (isUrl(location)) {
            FurnidataSourceResolver.Source source = FurnidataSourceResolver.resolveConfigured(location, "", "");
            return source.ok() ? source.path() : null;
        }
        try {
            Path file = Path.of(location);
            return Files.isRegularFile(file) ? file : null;
        } catch (InvalidPathException _) {
            return null;
        }
    }

    private static boolean isUrl(String value) {
        if (value == null) return false;
        String lower = value.trim().toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }
}
