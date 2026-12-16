package polaris.threading.runnables.teleport;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.hotelview.HotelViewComposer;

/**
 * A teleport left its room and marked the user in the target room before the entry was decided:
 * banned there, or the room full, they ended up in neither room while the server counted them in the
 * target one.
 */
class TeleportEntryRefusalTest {

    private static Room room(boolean banned, int users, int max, boolean rights, User user) {
        Room room = mock(Room.class);
        when(room.isBanned(user)).thenReturn(banned);
        when(room.getUserCount()).thenReturn(users);
        when(room.getUsersMax()).thenReturn(max);
        when(room.hasRights(user)).thenReturn(rights);
        return room;
    }

    @Test
    void aBannedUserCannotTeleportIn() {
        User user = mock(User.class);

        assertFalse(TeleportActionThree.mayEnter(user, room(true, 1, 25, false, user)));
    }

    @Test
    void aFullRoomTurnsAVisitorAway() {
        User user = mock(User.class);

        assertFalse(TeleportActionThree.mayEnter(user, room(false, 25, 25, false, user)));
        assertTrue(TeleportActionThree.mayEnter(user, room(false, 25, 25, true, user)), "rights holders still enter");
    }

    @Test
    void staffKeepTheirDoorPermissions() {
        User staff = mock(User.class);
        when(staff.hasPermission(Permission.ACC_ENTERANYROOM)).thenReturn(true);
        when(staff.hasPermission(Permission.ACC_FULLROOMS)).thenReturn(true);

        assertTrue(TeleportActionThree.mayEnter(staff, room(true, 25, 25, false, staff)));
    }

    @Test
    void anOpenRoomLetsTheUserIn() {
        User user = mock(User.class);

        assertTrue(TeleportActionThree.mayEnter(user, room(false, 3, 25, false, user)));
    }

    @Test
    void theTeleportChecksBeforeLeavingTheRoom() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/threading/runnables/teleport/TeleportActionThree.java"));

        int check = source.indexOf("!mayEnter(this.user, targetRoom)");
        int leave = source.indexOf("this.room.removeUser(this.user, false);");

        assertTrue(check > 0 && check < leave, "the entry is decided before the user leaves the room");
    }

    private static User userWith(UserInfo info, GameClient client) {
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(client);
        return user;
    }

    @Test
    void anEntryCountsOnlyWhenTheTargetIsLoadingOrHoldsTheUser() {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(7);
        User user = userWith(info, null);
        Room target = mock(Room.class);
        when(target.getId()).thenReturn(40);

        assertFalse(TeleportEntryRules.entered(user, target), "refused: neither loading nor in the room");

        when(info.getLoadingRoom()).thenReturn(40);
        assertTrue(TeleportEntryRules.entered(user, target));

        when(info.getLoadingRoom()).thenReturn(0);
        when(target.getUser(7)).thenReturn(user);
        assertTrue(TeleportEntryRules.entered(user, target));
    }

    @Test
    void aRefusedUserLeavesTheOldRoomForGood() {
        UserInfo info = mock(UserInfo.class);
        GameClient client = mock(GameClient.class);
        User user = userWith(info, client);
        Room oldRoom = mock(Room.class);
        RoomManager roomManager = mock(RoomManager.class);
        when(info.getCurrentRoom()).thenReturn(oldRoom);

        TeleportEntryRules.leaveAfterRefusal(user, oldRoom, roomManager);

        verify(roomManager).logExit(user);
        verify(info).setCurrentRoom(null);
        verify(roomManager).admitNextQueuedUser(oldRoom);
        verify(client).sendResponse(any(HotelViewComposer.class));
    }

    @Test
    void aUserAlreadyElsewhereIsLeftAlone() {
        UserInfo info = mock(UserInfo.class);
        User user = userWith(info, mock(GameClient.class));
        RoomManager roomManager = mock(RoomManager.class);
        when(info.getCurrentRoom()).thenReturn(mock(Room.class));

        TeleportEntryRules.leaveAfterRefusal(user, mock(Room.class), roomManager);

        verify(roomManager, never()).logExit(user);
        verify(info, never()).setCurrentRoom(null);
    }

    @Test
    void theTeleportAndTheArrowLeaveTheOldRoomWhenTheTargetRefuses() throws Exception {
        String teleport = Files.readString(
                Path.of("src/main/java/polaris/threading/runnables/teleport/TeleportActionThree.java"));
        String arrow =
                Files.readString(Path.of("src/main/java/polaris/hotel/items/interactions/InteractionArrow.java"));

        int refused = teleport.indexOf("!TeleportEntryRules.entered(this.user, targetRoom)");
        assertTrue(
                refused > 0 && refused < teleport.indexOf("setCurrentRoom(targetRoom)"),
                "checked before the target becomes current");
        assertTrue(arrow.contains("!TeleportEntryRules.entered(user, targetRoom)"));
    }
}
