package polaris.hotel.items.interactions.wired.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** What a chest shows above its lid in each of the official preview modes. */
class ChestPreviewTest {
    private static final long SEED = 5;
    private static final long GIVE_SEED = 77;

    private static ChestFurniStoredItem item(int id, int sprite) {
        ChestFurniStoredItem item = new ChestFurniStoredItem();
        item.inventoryId = id;
        item.baseItemId = sprite;
        item.spriteId = sprite;
        item.extradata = "0";
        return item;
    }

    /** Ids 1 to 6, oldest first; three of type 10, two of type 20, one of type 30. */
    private static List<ChestFurniStoredItem> items() {
        return new ArrayList<>(List.of(item(1, 10), item(2, 10), item(3, 20), item(4, 30), item(5, 20), item(6, 10)));
    }

    private static List<Integer> ids(List<ChestFurniStoredItem> items) {
        return items.stream().map(item -> item.inventoryId).toList();
    }

    private static List<Integer> picked(List<ChestFurniStoredItem> items, int mode, int amount) {
        return ids(ChestPreview.pick(items, mode, amount, SEED, GIVE_SEED));
    }

    @Test
    void theNewestAndTheOldestAreShownInTheirOrder() {
        assertEquals(List.of(), picked(items(), 0, 4));
        assertEquals(List.of(6, 5, 4), picked(items(), 3, 3));
        assertEquals(List.of(1, 2, 3), picked(items(), 5, 3));
    }

    @Test
    void differentTypesComeFirstAndTheRestFillsUp() {
        assertEquals(List.of(6, 5, 4, 3), picked(items(), 4, 4));
        assertEquals(List.of(1, 3, 4, 2), picked(items(), 6, 4));

        List<Integer> random = picked(items(), 2, 3);
        assertEquals(
                3,
                new HashSet<>(items().stream()
                                .filter(item -> random.contains(item.inventoryId))
                                .map(item -> item.spriteId)
                                .toList())
                        .size());
    }

    @Test
    void aRandomPreviewStaysAsItIsUntilTheContentsChange() {
        List<ChestFurniStoredItem> items = items();
        List<Integer> shown = picked(items, 1, 3);
        assertEquals(shown, picked(items, 1, 3));

        items.removeIf(item -> !shown.contains(item.inventoryId));
        assertEquals(shown, picked(items, 1, 3), "items that were not on show make no difference");
        assertNotEquals(picked(items(), 1, 6), ids(ChestPreview.pick(items(), 1, 6, SEED + 1, GIVE_SEED)), "per chest");
    }

    @Test
    void theAnnouncedItemsAreTheOnesWiredGivesAway() {
        ChestStorage chest = new ChestStorage();
        for (ChestFurniStoredItem item : items()) chest.addFurniItem(item);
        chest.setPreview(ChestPreview.NEXT_GIVEN, 3);

        List<Integer> announced = ids(chest.previewedFurni());
        List<Integer> given = ids(chest.removeFurniInOrder(0, 3, new Random(1)));

        assertEquals(announced, given);
        assertTrue(ids(chest.previewedFurni()).stream().noneMatch(given::contains));
    }
}
