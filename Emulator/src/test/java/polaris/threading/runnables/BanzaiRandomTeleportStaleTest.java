package polaris.threading.runnables;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;

/** A Banzai teleport whose target was picked up, or whose unit left, moves nobody. */
class BanzaiRandomTeleportStaleTest {

    @Test
    void aPickedUpTargetMovesNobodyAndTheUnitWalksOn() {
        Room room = mock(Room.class);
        UserItem from = mock(UserItem.class);
        UserItem to = mock(UserItem.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(room.isLoaded()).thenReturn(true);
        when(to.getId()).thenReturn(9);
        when(room.getUserItem(9)).thenReturn(null);
        when(room.getRoomUnits()).thenReturn(Set.of(unit));

        assertFalse(BanzaiRandomTeleport.stillThere(room, to, unit));

        new BanzaiRandomTeleport(from, to, unit, room).run();

        verify(unit).setCanWalk(true);
        verify(room, never())
                .getTopItemAt(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
        verify(to, never()).setExtradata(org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void aUnitThatLeftIsNotMoved() {
        Room room = mock(Room.class);
        UserItem to = mock(UserItem.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(room.isLoaded()).thenReturn(true);
        when(to.getId()).thenReturn(9);
        when(room.getUserItem(9)).thenReturn(to);
        when(room.getRoomUnits()).thenReturn(Set.of());

        assertFalse(BanzaiRandomTeleport.stillThere(room, to, unit));

        when(room.getRoomUnits()).thenReturn(Set.of(unit));
        assertTrue(BanzaiRandomTeleport.stillThere(room, to, unit));
    }
}
