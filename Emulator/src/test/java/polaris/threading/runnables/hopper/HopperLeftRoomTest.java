package polaris.threading.runnables.hopper;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;

/**
 * The hopper steps run seconds apart. A user who left in between was still put on the hopper's tile and sent to
 * another room; a hopper picked up in between still sent its user away.
 */
class HopperLeftRoomTest {

    @Test
    void aUserWhoLeftTheRoomIsNotMovedOntoTheHopper() {
        Room room = room(5);
        UserItem hopper = hopperIn(room);
        GameClient client = clientIn(mock(Room.class), 0);

        new HopperActionOne(hopper, room, client).run();

        verify(room, never()).getLayout();
        verify(hopper).setExtradata("0");
        verify(room).updateItem(hopper);
    }

    @Test
    void aPickedUpHopperSendsNobodyAway() {
        Room room = room(5);
        UserItem hopper = mock(UserItem.class);
        when(hopper.getId()).thenReturn(9);
        GameClient client = clientIn(room, 0);

        new HopperActionTwo(hopper, room, client).run();

        verify(hopper, never()).setExtradata("2");
        verify(room, never()).updateItem(hopper);
    }

    @Test
    void aUserStillLoadingTheTargetRoomCountsAsThere() {
        Room target = room(7);
        GameClient client = clientIn(null, 7);

        assertSame(client.getUser(), HopperGuard.userIn(client, target));
        assertNull(HopperGuard.userIn(client, room(8)));
    }

    private static Room room(int id) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(id);
        return room;
    }

    private static UserItem hopperIn(Room room) {
        UserItem hopper = mock(UserItem.class);
        when(hopper.getId()).thenReturn(9);
        when(room.getUserItem(9)).thenReturn(hopper);
        return hopper;
    }

    private static GameClient clientIn(Room current, int loading) {
        UserInfo info = mock(UserInfo.class);
        when(info.getCurrentRoom()).thenReturn(current);
        when(info.getLoadingRoom()).thenReturn(loading);
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getRoomUnit()).thenReturn(mock(RoomUnit.class));
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        return client;
    }
}
