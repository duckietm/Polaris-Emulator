package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.catalog.ClothItem;
import polaris.hotel.users.inventory.WardrobeComponent;

class GiveUserClothingContractTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveUserClothing.java"));
    }

    @Test
    void validatesUsersAndClothingBeforeWritingInventoryRows() throws Exception {
        String source = source();

        assertTrue(
                source.contains("object.user_id <= 0 || object.clothing_id <= 0"),
                "Clothing grants must reject invalid identifiers");
        assertTrue(
                source.contains("userExists(dataSource, object.user_id)"),
                "Clothing grants must reject missing users before inserting rows");
        assertTrue(
                source.contains("clothingExists(dataSource, object.clothing_id)"),
                "Clothing grants must reject catalog clothing ids that do not exist");
        assertTrue(source.contains("catalog_clothing"), "Clothing grants must validate against catalog_clothing");
    }

    @Test
    void handlesDuplicateGrantsWithoutSurfacingSqlErrors() throws Exception {
        String source = source();

        assertTrue(
                source.contains("INSERT IGNORE INTO users_clothing"), "Duplicate clothing grants should be idempotent");
        assertTrue(source.contains("SYSTEM_ERROR"), "Unexpected SQL failures must be surfaced to the RCON caller");
    }

    @Test
    void anOnlineGrantUnlocksTheFigureSetsTheLookIsCheckedAgainst() {
        IntSet clothing = new IntOpenHashSet();
        IntSet sets = new IntOpenHashSet();
        WardrobeComponent wardrobe = mock(WardrobeComponent.class);
        when(wardrobe.getClothing()).thenReturn(clothing);
        when(wardrobe.getClothingSets()).thenReturn(sets);

        ClothItem item = mock(ClothItem.class);
        item.setId = new int[] {3001, 3002};
        GiveUserClothing.addToWardrobe(wardrobe, 12, item);

        assertTrue(clothing.contains(12));
        assertEquals(new IntOpenHashSet(new int[] {3001, 3002}), sets);

        GiveUserClothing.addToWardrobe(wardrobe, 13, null);
        assertTrue(clothing.contains(13), "clothing the hotel has not loaded yet still counts as owned");
        assertFalse(sets.contains(0));
    }

    @Test
    void aDatabaseFailureWhileCheckingIsASystemErrorNotAMissingUser() throws Exception {
        String source = source();

        assertTrue(source.contains("throws SQLException"), "the lookups must not turn a failure into \"not found\"");
        assertFalse(source.contains("return false;\n        }\n    }"), "no lookup swallows its SQL failure");
    }
}
