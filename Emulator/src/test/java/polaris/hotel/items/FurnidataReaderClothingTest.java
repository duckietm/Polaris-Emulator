package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FurnidataReaderClothingTest {

    private static final String FURNIDATA = """
        {
          "roomitemtypes": { "furnitype": [
            { "id": 18387, "classname": "clothing_toastfriend", "specialtype": 23, "customparams": "6539" },
            { "id": 5986, "classname": "clothing_mockymouse", "specialtype": 23, "customparams": "3359, 3360,3361" },
            { "id": 5987, "classname": "clothing_mockymouse*2", "specialtype": 23, "customparams": "3359" },
            { "id": 5988, "classname": "clothing_broken", "specialtype": 23, "customparams": "not sets" },
            { "id": 10, "classname": "chair_norja", "specialtype": 1, "customparams": "12" }
          ]},
          "wallitemtypes": { "furnitype": [] }
        }
        """;

    @Test
    void collectsEachClothingFurniWithTheFigureSetsItUnlocks(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, FURNIDATA);
        FurnidataReader reader = new FurnidataReader(file, 64 * 1024 * 1024);

        reader.read();

        // Only clothing (specialtype 23) with set ids; a colour variant is the same clothing.
        assertEquals(
                Map.of("clothing_toastfriend", "6539", "clothing_mockymouse", "3359,3360,3361"), reader.clothingSets());
    }
}
