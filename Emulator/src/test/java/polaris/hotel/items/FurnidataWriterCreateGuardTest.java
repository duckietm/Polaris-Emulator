package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The create guard of the furni editor: an entry that already exists is an edit, whatever id it shares. */
class FurnidataWriterCreateGuardTest {

    private static final String SHARED_ID = "{ \"roomitemtypes\": { \"furnitype\": [\n"
            + "  { \"id\": 40, \"classname\": \"imported_lamp\", \"name\": \"Lamp\", \"description\": \"\" },\n"
            + "  { \"id\": 40, \"classname\": \"imported_rug\", \"name\": \"Rug\", \"description\": \"\" }\n"
            + "] }, \"wallitemtypes\": { \"furnitype\": [] } }";

    @Test
    void anExistingEntryThatSharesItsIdWithAnEarlierOneIsAnEdit(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, SHARED_ID);
        FurnidataWriter writer = new FurnidataWriter(file, false, 64L * 1024 * 1024, 10);

        FurnidataWriter.CreateResult result = writer.create(
                "imported_rug",
                40,
                FurnitureType.FLOOR,
                "{\"id\":40,\"classname\":\"imported_rug\",\"name\":\"Rug\",\"description\":\"\"}",
                null);

        assertEquals(FurnidataWriter.CreateResult.ALREADY_EXISTS, result);
        assertEquals(SHARED_ID, Files.readString(file), "nothing is written");
    }

    @Test
    void aNewClassnameOnATakenIdIsStillACollision(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("FurnitureData.json");
        Files.writeString(file, SHARED_ID);
        FurnidataWriter writer = new FurnidataWriter(file, false, 64L * 1024 * 1024, 10);

        FurnidataWriter.CreateResult result = writer.create(
                "new_rug",
                40,
                FurnitureType.FLOOR,
                "{\"id\":40,\"classname\":\"new_rug\",\"name\":\"New rug\",\"description\":\"\"}",
                null);

        assertEquals(FurnidataWriter.CreateResult.ID_COLLISION, result);
    }
}
