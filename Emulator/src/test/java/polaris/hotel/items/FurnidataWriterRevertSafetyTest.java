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
import java.util.OptionalLong;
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
                baks.getFirst().matches("FurnitureData\\.json\\.bak\\.\\d{8}-\\d{6}-\\d{3}(-\\d+)?"),
                "unexpected backup name " + baks.getFirst());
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
    void foreignBackupNamesAreNeitherListedNorPruned(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        Path odd = file.resolveSibling("FurnitureData.json.bak.manual-copy");
        Files.writeString(odd, BASE);
        Path legacy = legacyBackup(file, 999_999_999_999_999L, BASE, System.currentTimeMillis() - 86_400_000L);

        assertEquals(List.of(legacy), FurnidataWriter.backupsNewestFirst(file));
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 1);
        writer.write("chair_a", "X1", "d");
        writer.write("chair_a", "X2", "d");
        assertTrue(Files.exists(odd), "a hand-made copy must never be pruned");
        assertFalse(Files.exists(legacy));
    }

    @Test
    void theBackupJustWrittenIsNeverPrunedEvenIfTheClockWentBack(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        Files.writeString(file.resolveSibling("FurnitureData.json.bak.20990101-000000-000"), "{}");
        Files.writeString(file.resolveSibling("FurnitureData.json.bak.20990102-000000-000"), "{}");

        new FurnidataWriter(file, false, MAX, 2).write("chair_a", "X1", "d");

        List<Path> baks = FurnidataWriter.backupsNewestFirst(file);
        assertEquals(2, baks.size(), "kept " + baks);
        assertTrue(
                baks.stream().anyMatch(p -> !p.getFileName().toString().contains("2099")),
                "the fresh backup must survive: " + baks);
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

        // Without a 'create' audit row the entry is not ours to remove.
        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("new_chair"));
        assertTrue(find(file, "new_chair") != null);

        long createdAt = System.currentTimeMillis() / 1000L;
        assertEquals(
                FurnidataWriter.RevertResult.REMOVED,
                writer.revertEntry(
                        "new_chair",
                        null,
                        cn -> cn.equals("new_chair") ? OptionalLong.of(createdAt) : OptionalLong.empty()));

        assertEquals(null, find(file, "new_chair"));
        for (String cn : List.of("chair_a", "chair_b", "chair_c", "poster_a", "poster_b")) {
            assertTrue(find(file, cn) != null, cn + " must survive");
        }
    }

    @Test
    void anEntryAddedByAnotherToolIsNeverRemoved(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d"); // backup without tool_chair
        // A ripper / catalogue merge adds an entry outside the editor.
        String withTool = Files.readString(file)
                .replaceFirst("\"furnitype\": \\[\n", "\"furnitype\": [\n" + entry(70, "tool_chair", "Tool") + ",\n");
        Files.writeString(file, withTool);
        assertTrue(find(file, "tool_chair") != null);
        // A 'create' row older than that backup does not make it the editor's.
        FurnidataWriter.CreateLog oldCreate = _ -> OptionalLong.of(1_000L);

        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("tool_chair", null, oldCreate));
        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("tool_chair"));
        assertEquals(withTool, Files.readString(file));
    }

    @Test
    void legacyBackupsAreNeverARevertSource(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE.replace("\"Chair A\"", "\"Chair A edited\""));
        legacyBackup(file, 12L, BASE, System.currentTimeMillis());
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);

        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("chair_a"));
        assertEquals("Chair A edited", nameOf(file, "chair_a"));
    }

    @Test
    void aSecondRevertStepsFurtherBackInsteadOfUndoingTheFirst(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 2);
        writer.write("chair_a", "Chair A v1", "d");
        writer.write("chair_a", "Chair A v2", "d");

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_a"));
        assertEquals("Chair A v1", nameOf(file, "chair_a"));
        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_a"));
        assertEquals("Chair A", nameOf(file, "chair_a"));
        assertEquals(FurnidataWriter.RevertResult.NOTHING_TO_REVERT, writer.revertEntry("chair_a"));
        assertEquals("Chair A", nameOf(file, "chair_a"));

        // Revert backups do not push the edit history out of retention.
        List<String> names = backupNames(dir);
        assertEquals(2, names.stream().filter(n -> !n.endsWith("-r")).count(), "kept " + names);
        assertTrue(names.stream().anyMatch(n -> n.endsWith("-r")), "kept " + names);
    }

    @Test
    void revertRestoresOnlyTheFieldsTheEditorWrites(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(
                file,
                doc(
                        "  { \"id\": 1, \"classname\": \"chair_a\", \"revision\": 1, \"xdim\": 1,"
                                + " \"name\": \"Chair A\", \"description\": \"d\" }",
                        ""));
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d");
        writer.writeStructure("chair_a", java.util.Map.of("xdim", "2"));
        // Another tool bumps the revision afterwards.
        Files.writeString(file, Files.readString(file).replace("\"revision\": 1", "\"revision\": 7"));

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("chair_a"));
        JsonObject after = find(file, "chair_a");
        assertEquals(1, after.get("xdim").getAsInt());
        assertEquals("Chair A edited", after.get("name").getAsString());
        assertEquals(7, after.get("revision").getAsInt(), "fields the editor does not write stay as they are");
    }

    @Test
    void revertRefusesWhenTheBackupHasAnotherId(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d");
        String renumbered = Files.readString(file).replace("\"id\": 1,", "\"id\": 901,");
        Files.writeString(file, renumbered);

        assertEquals(FurnidataWriter.RevertResult.ID_MISMATCH, writer.revertEntry("chair_a"));
        assertEquals(renumbered, Files.readString(file));
    }

    @Test
    void revertHonoursTheSectionAndIgnoresCommentedEntries(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.jsonc");
        Files.writeString(
                file,
                "{ \"roomitemtypes\": { \"furnitype\": [\n"
                        + "  // { \"id\": 5, \"classname\": \"twin\", \"name\": \"commented\" },\n"
                        + entry(5, "twin", "Twin floor") + "\n] },\n"
                        + "  \"wallitemtypes\": { \"furnitype\": [\n" + entry(6, "twin", "Twin wall") + "\n] } }");
        Files.copy(file, file.resolveSibling("FurnitureData.jsonc.bak.20200101-000000-000"));
        String edited = Files.readString(file)
                .replace("\"Twin floor\"", "\"Floor edited\"")
                .replace("\"Twin wall\"", "\"Wall edited\"");
        Files.writeString(file, edited);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);

        assertEquals(FurnidataWriter.RevertResult.REVERTED, writer.revertEntry("twin", FurnitureType.WALL, null));
        String after = Files.readString(file);
        assertTrue(after.contains("\"Twin wall\""), after);
        assertTrue(after.contains("\"Floor edited\""), after);
        assertTrue(after.contains("\"commented\""), "the comment stays as it was");
    }

    @Test
    void revertBacksUpTheCurrentFileFirst(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, BASE);
        FurnidataWriter writer = new FurnidataWriter(file, false, MAX, 10);
        writer.write("chair_a", "Chair A edited", "d");
        String beforeRevert = Files.readString(file);

        writer.revertEntry("chair_a");

        Path newest = FurnidataWriter.backupsNewestFirst(file).getFirst();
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

    // The deprecated revert stays public for plugins and is covered here.
    @SuppressWarnings("deprecation")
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

    // The deprecated revert stays public for plugins and is covered here.
    @SuppressWarnings("deprecation")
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
    void guardCountsRemovedClassnamesNotNetTotals() {
        StringBuilder replaced = new StringBuilder();
        for (int i = 1; i <= 200; i++) {
            if (i > 1) replaced.append(",\n");
            // 60 classnames swapped for new ones: the total stays 200
            replaced.append(entry(i, i <= 60 ? "other_" + i : "furni_" + i, "x"));
        }
        assertTrue(FurnidataWriter.guardViolation(manyFloor(200), doc(replaced.toString(), ""), 50, 100.0) != null);
    }

    @Test
    void guardCountsChangedIds() {
        String renumbered = manyFloor(200).replace("\"id\": ", "\"id\": 9");
        assertTrue(FurnidataWriter.guardViolation(manyFloor(200), renumbered, 50, 100.0) != null);
        assertEquals(null, FurnidataWriter.guardViolation(manyFloor(200), manyFloor(200), 50, 1.0));
    }

    @Test
    void guardRefusesAnUnparsableResultEvenOverAnUnparsableFile() {
        assertTrue(FurnidataWriter.guardViolation("{ broken", "{ still broken", 50, 1.0) != null);
        assertEquals(null, FurnidataWriter.guardViolation("{ broken", manyFloor(3), 50, 1.0));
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
