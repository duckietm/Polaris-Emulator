package polaris.hotel.catalog;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemInteraction;
import polaris.hotel.items.interactions.InteractionClothing;
import polaris.hotel.items.interactions.InteractionDefault;

class ClothingCatalogSyncTest {

    @Test
    void readsTheFigureSetIdsFromCustomParams() {
        assertEquals("6539", ClothingCatalogSync.setIdsOf("6539"));
        assertEquals("3359,3360,3361", ClothingCatalogSync.setIdsOf(" 3359, 3360 ,3361 "));
        assertNull(ClothingCatalogSync.setIdsOf(""));
        assertNull(ClothingCatalogSync.setIdsOf("hat_U_fish"));
        assertNull(ClothingCatalogSync.setIdsOf("1,,2"));
        assertNull(ClothingCatalogSync.setIdsOf(null));
        // Only zeros unlock nothing.
        assertNull(ClothingCatalogSync.setIdsOf("0"));
        assertNull(ClothingCatalogSync.setIdsOf("0,00"));
        assertEquals("0,4972", ClothingCatalogSync.setIdsOf("0,4972"));
    }

    @Test
    void givesRowsThatUnlockNothingTheFurnidataSetIdsAndKeepsRealRows() {
        Map<String, String> furnidata = new LinkedHashMap<>();
        furnidata.put("clothing_nfttophat", "4972");
        furnidata.put("clothing_nfthabbohoodie", "4952,4953");
        furnidata.put("clothing_gatsby", "9999");
        furnidata.put("clothing_unknown", "0");

        Map<String, String> existing = new LinkedHashMap<>();
        existing.put("CLOTHING_NFTTOPHAT", "0");
        existing.put("clothing_nfthabbohoodie", "");
        existing.put("clothing_gatsby", "3322");
        existing.put("clothing_unknown", "0");
        existing.put("clothing_not_in_furnidata", "0");

        assertEquals(
                Map.of("CLOTHING_NFTTOPHAT", "4972", "clothing_nfthabbohoodie", "4952,4953"),
                ClothingCatalogSync.repairableRows(furnidata, existing));
    }

    @Test
    void neverAddsARowWithoutSetIds() {
        Map<String, String> furnidata = new LinkedHashMap<>();
        furnidata.put("clothing_nftzero", "0");

        assertEquals(Map.of(), ClothingCatalogSync.missingRows(furnidata, List.of()));
    }

    @Test
    void addsOnlyTheClothingCatalogClothingLacksAndKeepsTheHotelsOwnRows() {
        Map<String, String> furnidata = new LinkedHashMap<>();
        furnidata.put("clothing_gatsby", "9999");
        furnidata.put("clothing_toastfriend", "6539");
        furnidata.put("clothing_goosefriend", "5826");
        furnidata.put("clothing_broken", "abc");
        furnidata.put("clothing_" + "x".repeat(80), "1");

        // The hotel's own clothing_gatsby row stays as it is (also written in other case).
        Map<String, String> missing =
                ClothingCatalogSync.missingRows(furnidata, List.of("CLOTHING_GATSBY", "clothing_goosefriend"));

        assertEquals(Map.of("clothing_toastfriend", "6539"), missing);
    }

    private static Item item(
            String name, Class<? extends polaris.hotel.users.UserItem> interaction, String customParams) {
        Item item = mock(Item.class);
        when(item.getName()).thenReturn(name);
        when(item.getCustomParams()).thenReturn(customParams);
        when(item.getInteractionType()).thenReturn(new ItemInteraction(interaction.getSimpleName(), interaction));
        return item;
    }

    @Test
    void readsTheClothingFurniOfTheHotelFromTheirCustomParams() {
        Map<String, String> clothing = ClothingCatalogSync.fromItems(List.of(
                item("clothing_toastfriend", InteractionClothing.class, "6539"),
                item("clothing_gatsby", InteractionClothing.class, "3442, 3443"),
                item("clothing_unlinked", InteractionClothing.class, ""),
                item("chair_norja", InteractionDefault.class, "12")));

        assertEquals(Map.of("clothing_toastfriend", "6539", "clothing_gatsby", "3442,3443"), clothing);
    }
}
