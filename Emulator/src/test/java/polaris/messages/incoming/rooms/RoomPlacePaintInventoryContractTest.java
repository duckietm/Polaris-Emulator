package polaris.messages.incoming.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A paint is spent from the inventory before it decorates the room: a plugin that keeps it must not keep both. */
class RoomPlacePaintInventoryContractTest {

    @Test
    void thePaintLeavesTheInventoryBeforeItIsApplied() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/rooms/RoomPlacePaintEvent.java"));

        int removal = source.indexOf(
                "if (!this.client.getUser().getInventory().getItemsComponent().tryRemoveUserItem(item)) return;");
        int floor = source.indexOf("room.setFloorPaint(");
        int delete = source.indexOf("item.needsDelete(true);");

        assertTrue(removal >= 0 && removal < floor && removal < delete, "the paint is spent first:\n" + source);
        assertFalse(source.contains(".removeUserItem(item)"), "the result of the removal is not ignored:\n" + source);
    }
}
