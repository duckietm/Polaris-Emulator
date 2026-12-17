package polaris.threading.runnables;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.interactions.InteractionCannon;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;

class CannonKickActionTest {

    @Test
    void aCannonPickedUpBeforeItFiresKicksNobody() {
        InteractionCannon cannon = mock(InteractionCannon.class);
        Room room = mock(Room.class);
        when(room.isLoaded()).thenReturn(true);
        when(cannon.getId()).thenReturn(5);
        when(room.getUserItem(5)).thenReturn(null);

        GameClient client = mock(GameClient.class);
        User shooter = mock(User.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(client.getUser()).thenReturn(shooter);
        when(shooter.getRoomUnit()).thenReturn(unit);

        new CannonKickAction(cannon, room, client).run();

        // The one who fired walks again; nobody in front of where it stood is kicked.
        verify(unit).setCanWalk(true);
        verify(room, never()).getLayout();
    }

    @Test
    void aShooterWhoLoggedOutDoesNotStopTheCheck() {
        InteractionCannon cannon = mock(InteractionCannon.class);
        Room room = mock(Room.class);
        when(room.isLoaded()).thenReturn(true);
        when(cannon.getId()).thenReturn(5);

        new CannonKickAction(cannon, room, mock(GameClient.class)).run();

        verify(room, never()).getLayout();
    }
}
