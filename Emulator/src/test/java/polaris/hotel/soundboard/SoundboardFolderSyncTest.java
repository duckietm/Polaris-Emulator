package polaris.hotel.soundboard;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SoundboardFolderSyncTest {
    private static final String MANIFEST = """
            {\r
                "categories": [\r
                    { "id": "reactions", "label": "Reactions" }\r
                ],\r
                "soundboard": [\r
                    { "classname": "bong", "name": "Bong", "file": "bong.ogg", "category": "reactions", "tone": "gold" }\r
                ]\r
            }\r
            """;

    @TempDir
    Path folder;

    @Test
    void cleansNamesOfUploadedClips() {
        assertEquals("annamo_bene", SoundboardFolderSync.cleanClassname("1724102662Annamo bene"));
        assertEquals("perche_no", SoundboardFolderSync.cleanClassname("Perché   no!"));
        assertEquals("sound", SoundboardFolderSync.cleanClassname("!!!"));
        assertEquals("2024", SoundboardFolderSync.cleanClassname("2024"));
        assertEquals("Annamo bene", SoundboardFolderSync.displayName("1724102662Annamo bene"));
        assertEquals("Annamo bene", SoundboardFolderSync.displayName("annamo_bene"));
    }

    @Test
    void addsNewClipsToTheManifestAndTheCatalogOnce() throws Exception {
        Path sounds = Files.createDirectory(this.folder.resolve("soundboard"));
        Path manifest = this.folder.resolve("SoundData.json");
        Files.writeString(manifest, MANIFEST, StandardCharsets.UTF_8);
        Files.writeString(sounds.resolve("bong.ogg"), "x");
        Files.writeString(sounds.resolve("1724102662Annamo bene.MP3"), "x");
        Files.writeString(sounds.resolve("notes.txt"), "x");

        Set<String> catalog = new HashSet<>(List.of("bong"));
        List<String> pads = new ArrayList<>();
        SoundboardFolderSync.Report report =
                SoundboardFolderSync.run(sounds, manifest, "", catalog::contains, (classname, name) -> {
                    pads.add(classname + "|" + name);
                    catalog.add(classname);
                    return true;
                });

        assertEquals(List.of("1724102662Annamo bene.MP3 -> annamo_bene.mp3"), report.renamed());
        assertEquals(List.of("annamo_bene"), report.addedToManifest());
        assertEquals(List.of("annamo_bene|Annamo bene"), pads);
        assertEquals(1, report.unchanged());
        assertTrue(Files.exists(sounds.resolve("annamo_bene.mp3")));
        assertTrue(Files.exists(this.folder.resolve("SoundData.json.bak")));

        String written = Files.readString(manifest, StandardCharsets.UTF_8);
        assertTrue(written.contains("\r\n"));
        JsonArray entries = JsonParser.parseString(written).getAsJsonObject().getAsJsonArray("soundboard");
        assertEquals(2, entries.size());
        JsonObject added = entries.get(1).getAsJsonObject();
        assertEquals("annamo_bene.mp3", added.get("file").getAsString());
        assertEquals("reactions", added.get("category").getAsString());
        assertTrue(SoundboardFolderSync.TONES.contains(added.get("tone").getAsString()));

        SoundboardFolderSync.Report again =
                SoundboardFolderSync.run(sounds, manifest, "", catalog::contains, (classname, name) -> {
                    throw new AssertionError("nothing new to add");
                });
        assertTrue(again.renamed().isEmpty());
        assertTrue(again.addedToManifest().isEmpty());
        assertEquals(2, again.unchanged());
    }

    @Test
    void addsAPadForAClipTheManifestAlreadyNames() throws Exception {
        Path manifest = this.folder.resolve("SoundData.json");
        Files.writeString(manifest, MANIFEST, StandardCharsets.UTF_8);
        Files.writeString(this.folder.resolve("bong.ogg"), "x");

        List<String> pads = new ArrayList<>();
        SoundboardFolderSync.Report report = SoundboardFolderSync.run(
                this.folder, manifest, "", classname -> false, (classname, name) -> pads.add(classname));

        assertEquals(List.of("bong"), pads);
        assertTrue(report.addedToManifest().isEmpty());
        assertFalse(Files.exists(this.folder.resolve("SoundData.json.bak")));
    }

    @Test
    void keepsTwoClipsWithTheSameCleanNameApart() throws Exception {
        Path manifest = this.folder.resolve("missing.json");
        Files.writeString(this.folder.resolve("Ciao.mp3"), "x");
        Files.writeString(this.folder.resolve("ciao!.ogg"), "x");

        SoundboardFolderSync.Report report = SoundboardFolderSync.run(
                this.folder, manifest, "effects", classname -> true, (classname, name) -> true);

        assertEquals(List.of("ciao", "ciao_2"), report.addedToManifest());
        assertTrue(Files.exists(this.folder.resolve("ciao.mp3")));
        assertTrue(Files.exists(this.folder.resolve("ciao_2.ogg")));
    }

    @Test
    void aPadRefusedOnItsOwnDoesNotHoldBackTheClipsAfterIt() throws Exception {
        Path manifest = this.folder.resolve("SoundData.json");
        Files.writeString(this.folder.resolve("a.mp3"), "x");
        Files.writeString(this.folder.resolve("b.mp3"), "x");
        List<String> tried = new ArrayList<>();

        SoundboardFolderSync.Report report = SoundboardFolderSync.run(
                this.folder, manifest, "", classname -> false, new SoundboardFolderSync.PadWriter() {
                    @Override
                    public boolean add(String classname, String name) {
                        throw new AssertionError("write decides");
                    }

                    @Override
                    public SoundboardFolderSync.PadOutcome write(String classname, String name) {
                        tried.add(classname);
                        return classname.equals("a")
                                ? SoundboardFolderSync.PadOutcome.SKIPPED
                                : SoundboardFolderSync.PadOutcome.ADDED;
                    }
                });

        assertEquals(List.of("a", "b"), tried);
        assertEquals(List.of("b"), report.addedToCatalog());
        assertFalse(report.catalogStopped());
    }

    @Test
    void stopsAddingPadsWhenTheCatalogRefuses() throws Exception {
        Path manifest = this.folder.resolve("SoundData.json");
        Files.writeString(this.folder.resolve("a.mp3"), "x");
        Files.writeString(this.folder.resolve("b.mp3"), "x");
        List<String> tried = new ArrayList<>();

        SoundboardFolderSync.Report report =
                SoundboardFolderSync.run(this.folder, manifest, "", classname -> false, (classname, name) -> {
                    tried.add(classname);
                    return false;
                });

        assertEquals(List.of("a"), tried);
        assertTrue(report.catalogStopped());
        assertEquals(List.of("a", "b"), report.addedToManifest());
    }
}
