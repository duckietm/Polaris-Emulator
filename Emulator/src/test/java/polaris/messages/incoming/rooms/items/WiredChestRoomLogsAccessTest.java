package polaris.messages.incoming.rooms.items;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;

/** Who may read the paged log of one chest without the right to read the room's wired. */
class WiredChestRoomLogsAccessTest {
    private static final int OWNER = 2;

    private static Room roomWith(int id, UserItem item) {
        Room room = mock(Room.class);
        when(room.getUserItem(id)).thenReturn(item);
        return room;
    }

    private static InteractionWiredChest chest() {
        InteractionWiredChest chest = mock(InteractionWiredChest.class);
        when(chest.getUserId()).thenReturn(OWNER);
        return chest;
    }

    private static User user(int id) {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    @Test
    void theOwnerReadsTheLogOfTheirOwnChest() {
        assertTrue(WiredChestRoomLogsEvent.ownsChest(roomWith(7, chest()), user(OWNER), 7));
    }

    @Test
    void someoneElsesChestTheWholeRoomAndOtherFurniStayClosed() {
        assertFalse(WiredChestRoomLogsEvent.ownsChest(roomWith(7, chest()), user(9), 7));
        assertFalse(WiredChestRoomLogsEvent.ownsChest(roomWith(7, chest()), user(OWNER), 0));
        assertFalse(WiredChestRoomLogsEvent.ownsChest(roomWith(7, mock(UserItem.class)), user(OWNER), 7));
        assertFalse(WiredChestRoomLogsEvent.ownsChest(roomWith(7, null), user(OWNER), 7));
    }

    @Test
    void theRightsCheckComesBeforeTheLogIsRead() throws Exception {
        String handler = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/rooms/items/WiredChestRoomLogsEvent.java"));

        int check = handler.indexOf("if (!room.canInspectWired(user) && !ownsChest(room, user, chestId)) return;");
        assertTrue(check > 0 && check < handler.indexOf("ChestTransactionLog.transactions("));
    }
}
