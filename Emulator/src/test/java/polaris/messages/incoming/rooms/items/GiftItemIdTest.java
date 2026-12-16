package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Furni that came out of a gift is listed with a negated id and the client sends it back that way. Placing,
 * selling and putting it in a wired chest refused it. (The gift window keeps the positive id: the
 * client reads -1 and below as "nothing opened", so it matches either sign when placing.)
 */
class GiftItemIdTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    @Test
    void aNegatedIdNamesTheSameInventoryItem() {
        assertEquals(5, RoomItemInputGuard.inventoryItemId(-5));
        assertEquals(5, RoomItemInputGuard.inventoryItemId(5));
        assertEquals(0, RoomItemInputGuard.inventoryItemId(0));
        assertEquals(0, RoomItemInputGuard.inventoryItemId(Integer.MIN_VALUE));
    }

    @Test
    void everyInventoryHandlerTakesTheGiftId() throws Exception {
        for (String file : new String[] {
            "messages/incoming/rooms/items/RoomPlaceItemEvent.java",
            "messages/incoming/rooms/items/PostItPlaceEvent.java",
            "messages/incoming/catalog/marketplace/SellItemEvent.java",
            "messages/incoming/rooms/items/ChestDepositInventoryItemEvent.java"
        }) {
            assertTrue(Files.readString(MAIN.resolve(file)).contains("RoomItemInputGuard.inventoryItemId("), file);
        }
    }
}
