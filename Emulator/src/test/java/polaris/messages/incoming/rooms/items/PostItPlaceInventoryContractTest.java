package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A note leaves the inventory before it goes on the wall: a plugin that keeps it there must not leave it in both. */
class PostItPlaceInventoryContractTest {

    @Test
    void theNoteLeavesTheInventoryBeforeItIsPlaced() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/rooms/items/PostItPlaceEvent.java"));

        int removal = source.indexOf(".tryRemoveUserItem(item)");
        int placement = source.indexOf("room.addUserItem(item);");

        assertTrue(removal >= 0 && removal < placement, "the note is taken out first:\n" + source);
        assertFalse(source.contains(".removeUserItem(item)"), "the result of the removal is not ignored:\n" + source);
    }
}
