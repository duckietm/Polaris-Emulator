package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Revert safety: the furni editor's revert of one furni once replaced a whole
 * 70k-entry furnidata with a weeks-old backup, because backups were named by
 * System.nanoTime() (which restarts at every boot) and the revert rewrote the
 * whole file.
 */
class FurnidataWriterRevertSafetyTest {

    private static final long MAX = 64L * 1024 * 1024;

    private static String doc(String floor, String wall) {
        return "{ \"roomitemtypes\": { \"furnitype\": [\n" + floor + "\n] },\n"
                + "  \"wallitemtypes\": { \"furnitype\": [\n" + wall + "\n] } }";
    }

    private static String entry(int id, String cn, String name) {
        return "  { \"id\": " + id + ", \"classname\": \"" + cn + "\", \"name\": \"" + name
                + "\", \"description\": \"d\" }";
    }

    private static final String BASE = doc(
            entry(1, "chair_a", "Chair A") + ",\n" + entry(2, "chair_b", "Chair B") + ",\n"
                    + entry(3, "chair_c", "Chair C"),
            entry(10, "poster_a", "Poster A") + ",\n" + entry(11, "poster_b", "Poster B"));

    private static JsonObject find(Path file, String cn) throws Exception {
        JsonObject root = FurnidataJson.parseObject(Files.readString(file));
        for (String section : List.of("roomitemtypes", "wallitemtypes")) {
            JsonArray arr = root.getAsJsonObject(section).getAsJsonArray("furnitype");
            for (JsonElement el : arr) {
                if (el.getAsJsonObject().get("classname").getAsString().equals(cn)) return el.getAsJsonObject();
            }
        }
        return null;
    }

    private static String nameOf(Path file, String cn) throws Exception {
        JsonObject o = find(file, cn);
        return o == null ? null : o.get("name").getAsString();
    }

    private static List<String> backupNames(Path dir) throws Exception {
        try (Stream<Path> s = Files.list(dir)) {
            return s.map(p -> p.getFileName().toString())
                    .filter(n -> n.contains(".bak."))
                    .sorted()
                    .toList();
        }
    }

    private static Path legacyBackup(Path file, long nanoStamp, String content, long mtimeMillis) throws Exception {
        Path bak = file.resolveSibling(file.getFileName() + ".bak." + nanoStamp);
        Files.writeString(bak, content);
        Files.setLastModifiedTime(bak, FileTime.fromMillis(mtimeMillis));
        return bak;
    }

    // ---- backup naming and choice ------------------------------------------------

    @Test
    void newBackupsCarryAWallClockTimestampInTheirName(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        new FurnidataWriter(file, false, MAX, 10).write("chair_a", "X", "d");

        List<String> baks = backupNames(dir);
        assertEquals(1, baks.size());
        assertTrue(
                baks.get(0).matches("FurnitureData\\.json\\.bak\\.\\d{8}-\\d{6}-\\d{3}(-\\d+)?"),
                "unexpected backup name " + baks.get(0));
    }

    @Test
    void legacyNanoTimeBackupsAreOrderedByModificationTimeAcrossAReboot(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        long now = System.currentTimeMillis();
        // Before the reboot: a huge nanoTime stamp, but written weeks ago.
        Path beforeReboot = legacyBackup(file, 987_654_321_000_000L, BASE, now - 20L * 86_400_000L);
        // After the reboot: nanoTime restarted, small stamp, written an hour ago.
        Path afterReboot = legacyBackup(file, 12_345L, BASE, now - 3_600_000L);

        List<Path> order = FurnidataWriter.backupsNewestFirst(file);
        assertEquals(List.of(afterReboot, beforeReboot), order);
    }

    @Test
    void newNamedBackupsAreAlwaysNewerThanLegacyOnes(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        long now = System.currentTimeMillis();
        // A legacy backup whose mtime is even in the future must still lose.
        Path legacy = legacyBackup(file, 987_654_321_000_000L, BASE, now + 86_400_000L);
        Path older = file.resolveSibling("FurnitureData.json.bak.20261101-120000-000");
        Path newer = file.resolveSibling("FurnitureData.json.bak.20261128-120000-000");
        Files.writeString(older, BASE);
        Files.writeString(newer, BASE);
        // mtimes deliberately inverted: the name wins for new-format backups.
        Files.setLastModifiedTime(older, FileTime.fromMillis(now));
        Files.setLastModifiedTime(newer, FileTime.fromMillis(now - 86_400_000L));

        assertEquals(List.of(newer, older, legacy), FurnidataWriter.backupsNewestFirst(file));
    }

    @Test
    void unparsableBackupNamesFallBackOnModificationTime(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        long now = System.currentTimeMillis();
        Path odd = file.resolveSibling("FurnitureData.json.bak.manual-copy");
        Files.writeString(odd, BASE);
        Files.setLastModifiedTime(odd, FileTime.fromMillis(now - 1_000L));
        Path legacy = legacyBackup(file, 999_999_999_999_999L, BASE, now - 86_400_000L);

        assertEquals(List.of(odd, legacy), FurnidataWriter.backupsNewestFirst(file));
    }

    @Test
    void retentionWithMixedNamesDropsTheLegacyBackupsFirst(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        long now = System.currentTimeMillis();
        legacyBackup(file, 987_654_321_000_000L, BASE, now - 86_400_000L);
        legacyBackup(file, 12L, BASE, now - 3_600_000L);

        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 2);
        writer.write("chair_a", "X1", "d");
        writer.write("chair_a", "X2", "d");

        List<String> baks = backupNames(dir);
        assertEquals(2, baks.size(), "kept " + baks);
        assertTrue(baks.stream().allMatch(n -> n.matches(".*\\.bak\\.\\d{8}-\\d{6}-\\d{3}(-\\d+)?")), "kept " + baks);
    }

    // ---- single-entry revert ---------------------------------------------------------

    @Test
    void revertingOneFloorFurniLeavesEveryOtherEntryAlone(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d");
        writer.write("chair_b", "Chair B edited", "d");
        writer.write("poster_a", "Poster A edited", "d");

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_a"));

        assertEquals("Chair A", nameOf(file, "chair_a"));
        assertEquals("Chair B edited", nameOf(file, "chair_b"));
        assertEquals("Chair C", nameOf(file, "chair_c"));
        assertEquals("Poster A edited", nameOf(file, "poster_a"));
        assertEquals("Poster B", nameOf(file, "poster_b"));
    }

    @Test
    void revertingOneWallFurniLeavesEveryOtherEntryAlone(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("poster_b", "Poster B edited", "d");
        writer.write("chair_c", "Chair C edited", "d");

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("poster_b"));

        assertEquals("Poster B", nameOf(file, "poster_b"));
        assertEquals("Chair C edited", nameOf(file, "chair_c"));
        assertEquals("Poster A", nameOf(file, "poster_a"));
    }

    @Test
    void revertUsesTheNewestBackupThatDiffersForThatFurni(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A v2", "d");
        writer.write("chair_a", "Chair A v3", "d");
        writer.write("chair_b", "Chair B edited", "d"); // newest backup holds chair_a v3

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_a"));
        assertEquals("Chair A v2", nameOf(file, "chair_a"));
    }

    @Test
    void revertRemovesAnEntryTheEditorCreated(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        assertEquals(
                FurnidataWriter.CreateResult.CREATED,
                writer.create(
                        "new_chair",
                        50,
                        FurnitureType.FLOOR,
                        "{\"id\":50,\"classname\":\"new_chair\",\"name\":\"New\",\"description\":\"\"}",
                        null));

        assertEquals(FurnidataWriter.RevertResult.REMOVED, writer.revertEntry("new_chair"));

        assertEquals(null, find(file, "new_chair"));
        for (String cn : List.of("chair_a", "chair_b", "chair_c", "poster_a", "poster_b")) {
            assertTrue(find(file, cn) != null, cn + " must survive");
        }
    }

    @Test
    void revertBacksUpTheCurrentFileFirst(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d");
        String beforeRevert = Files.readString(file);

        writer.revertEntry("chair_a");

        Path newest = FurnidataWriter.backupsNewestFirst(file).get(0);
        assertEquals(beforeRevert, Files.readString(newest));
    }

    @Test
    void theIncidentOnlyTouchesTheRevertedFurni(@TempDir Path dir) throws Exception {
        // The current file holds the full catalogue; the "highest" legacy stamp is a tiny
        // pre-reboot backup from weeks ago that lacks most entries.
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        long now = System.currentTimeMillis();
        String oldSmall = doc(entry(1, "chair_a", "Chair A ancient"), "");
        legacyBackup(file, 987_654_321_000_000L, oldSmall, now - 20L * 86_400_000L);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_c", "Chair C edited", "d");

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_c"));

        assertEquals("Chair C", nameOf(file, "chair_c"));
        assertEquals("Chair A", nameOf(file, "chair_a"));
        for (String cn : List.of("chair_b", "poster_a", "poster_b")) {
            assertTrue(find(file, cn) != null, cn + " must survive");
        }
    }

    @Test
    void revertWithoutAnyDifferingBackupReportsNothingToRevert(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("chair_a"));
        writer.write("chair_b", "Chair B edited", "d");
        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("chair_a"));
        assertEquals(FurnidataWriter.RevertResult.NOT_FOUND, writer.revertEntry("missing_furni"));
    }

    @Test
    void revertEntryWorksOnTheWinningSplitTier(@TempDir Path base) throws Exception {
        Path core = base.resolve("core");
        Path custom = base.resolve("custom");
        Files.createDirectories(core);
        Files.createDirectories(custom);
        Files.writeString(base.resolve("manifest.json"), "{ \"tiers\": [ \"core\", \"custom\" ] }");
        Files.writeString(core.resolve("manifest.json"), "{ \"files\": [ \"furnidata.json\" ] }");
        Files.writeString(custom.resolve("manifest.json"), "{ \"files\": [ \"furnidata.json\" ] }");
        Files.writeString(core.resolve("furnidata.json"), BASE);
        Files.writeString(custom.resolve("furnidata.json"), doc(entry(60, "custom_chair", "Custom"), ""));
        FurnidataWriter writer = new FurnidataWriter(base, true, MAX, 10);
        writer.write("custom_chair", "Custom edited", "d");
        writer.write("chair_a", "Chair A edited", "d");

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("custom_chair"));

        assertEquals("Custom", nameOf(custom.resolve("furnidata.json"), "custom_chair"));
        assertEquals("Chair A edited", nameOf(core.resolve("furnidata.json"), "chair_a"));
    }

    // ---- mass-removal guard ------------------------------------------------------------

    private static String manyFloor(int n) {
        StringBuilder b = new StringBuilder();
        for (int i = 1; i <= n; i++) {
            if (i > 1) b.append(",\n");
            b.append(entry(i, "furni_" + i, "Furni " + i));
        }
        return doc(b.toString(), "");
    }

    @Test
    void guardRefusesAWholeFileRestoreThatDropsMostEntries(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        String full = manyFloor(200);
        Files.writeString(file, full);
        legacyBackup(file, 5L, manyFloor(20), System.currentTimeMillis());
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);

        assertThrows(FurnidataWriter.MassRemovalException.class, writer::revertLastBackup);
        assertEquals(full, Files.readString(file), "a refused write must leave the file untouched");
    }

    @Test
    void forcedGuardAllowsTheRestore(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, manyFloor(200));
        String small = manyFloor(20);
        legacyBackup(file, 5L, small, System.currentTimeMillis());
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10).withRemovalGuard(50, 1.0, true);

        assertTrue(writer.revertLastBackup());
        assertEquals(small, Files.readString(file));
    }

    @Test
    void guardAllowsSmallRemovals() {
        assertFalse(FurnidataWriter.exceedsRemovalLimit(70_645, 70_644, 50, 1.0));
        assertFalse(FurnidataWriter.exceedsRemovalLimit(70_645, 70_595, 50, 1.0));
        assertTrue(FurnidataWriter.exceedsRemovalLimit(70_645, 70_594, 50, 1.0));
        assertTrue(FurnidataWriter.exceedsRemovalLimit(70_645, 17_596, 50, 1.0));
        // Small files: one entry may always go (an editor-created entry being reverted).
        assertFalse(FurnidataWriter.exceedsRemovalLimit(6, 5, 50, 1.0));
        assertTrue(FurnidataWriter.exceedsRemovalLimit(6, 4, 50, 1.0));
        // Growing or unchanged files never trip the guard.
        assertFalse(FurnidataWriter.exceedsRemovalLimit(10, 12, 50, 1.0));
    }
}
