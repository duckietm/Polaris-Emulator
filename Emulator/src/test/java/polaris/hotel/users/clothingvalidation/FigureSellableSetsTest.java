package polaris.hotel.users.clothingvalidation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FigureSellableSetsTest {

    private static final String FIGURE_DATA = """
            {"palettes": [], "setTypes": [
              {"type": "lg", "sets": [{"id": 3355, "sellable": false}, {"id": 3356, "sellable": true}]},
              {"type": "sh", "sets": [{"id": 5868, "sellable": 0}, {"id": 5869, "sellable": 1}, {"id": 5870}]}
            ]}""";

    @TempDir
    Path folder;

    private FigureSellableSets load() {
        FigureSellableSets sets = new FigureSellableSets();
        sets.load("", "", this.folder.resolve("FurnitureData.json"));
        return sets;
    }

    @Test
    void aSetTheFiguredataDoesNotSellIsFreeWhateverFurniUnlocksIt() throws IOException {
        Files.writeString(this.folder.resolve("FigureData.json"), FIGURE_DATA);
        FigureSellableSets figure = this.load();
        Set<Integer> unlockedByFurni = Set.of(3355, 3356, 5868, 5869, 9999);

        // 9999 is not in the figuredata: nothing says it is free.
        assertEquals(
                List.of(3356, 5869, 9999),
                SoldClothingCheck.unownedSoldSets(
                        "lg-3355-1.lg-3356-1.sh-5868-1.sh-5869-1.sh-5870-1.ha-9999-1",
                        setId -> unlockedByFurni.contains(setId) && !figure.isFree(setId),
                        new IntOpenHashSet()));
    }

    @Test
    void readsAChangedFileAgainAndKeepsWhatItKnewWhenItIsBroken() throws IOException {
        Path file = this.folder.resolve("FigureData.json");
        Files.writeString(file, FIGURE_DATA);
        FigureSellableSets figure = this.load();
        assertFalse(figure.isFree(3356));

        Files.writeString(file, FIGURE_DATA.replace("\"sellable\": true", "\"sellable\": false"));
        assertTrue(figure.isFree(3356));

        Files.writeString(file, "{ half");
        assertTrue(figure.isFree(3356));
    }

    @Test
    void withoutAFileNothingIsFree() {
        assertFalse(this.load().isFree(3355));
    }

    @Test
    void looksAtTheSettingThenBesideTheFurnidata() throws IOException {
        Path own = Files.writeString(this.folder.resolve("mine.json"), FIGURE_DATA);
        Path beside = Files.writeString(this.folder.resolve("FigureData.json"), FIGURE_DATA);
        Path split = Files.createDirectory(this.folder.resolve("furnidata"));

        assertEquals(own, FigureSellableSets.locate(own.toString(), "", split));
        assertEquals(beside, FigureSellableSets.locate("", "", split));
        assertEquals(
                "https://hotel.example/gamedata/config/FigureData.json",
                FigureSellableSets.besideUrl("https://hotel.example/gamedata/config/FurnitureData.json?t=1"));
    }

    @Test
    void namesTheLooksWithClubClothingOrClubColours() throws IOException {
        Files.writeString(this.folder.resolve("FigureData.json"), """
                {"palettes": [
                  {"id": 1, "colors": [{"id": 10, "club": 0}, {"id": 11, "club": 2}]},
                  {"id": 2, "colors": [{"id": 10, "club": 2}, {"id": 11, "club": 0}]}],
                 "setTypes": [
                  {"type": "hd", "paletteId": 1, "sets": [{"id": 180, "club": 0}]},
                  {"type": "ch", "paletteId": 2, "sets": [{"id": 210, "club": 0}, {"id": 211, "club": 2}]}]}""");
        FigureSellableSets figure = this.load();

        assertFalse(figure.needsClub("hd-180-10.ch-210-11"));
        assertTrue(figure.needsClub("hd-180-10.ch-211-11"));
        assertTrue(figure.needsClub("hd-180-11.ch-210-11"));
        assertTrue(figure.needsClub("hd-180-10.ch-210-11-10"));
        assertFalse(figure.needsClub(""));
        assertFalse(figure.needsClub(null));
        assertFalse(new FigureSellableSets().needsClub("ch-211-11"));
    }
}
