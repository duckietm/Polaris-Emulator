package polaris.threading.runnables;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionPushable;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUserRotation;

class KickBallActionTest {

    @Test
    void aBallPickedUpMidRollStopsRolling() {
        InteractionPushable ball = mock(InteractionPushable.class);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(7);
        when(room.isLoaded()).thenReturn(true);
        when(ball.getId()).thenReturn(42);
        when(ball.getRoomId()).thenReturn(0);
        when(room.getUserItem(42)).thenReturn(null);

        assertFalse(KickBallAction.stillInRoom(ball, room));

        new KickBallAction(ball, room, null, RoomUserRotation.EAST, 5, false).run();

        verify(room, never()).getLayout();
        verify(ball, never()).getX();
    }

    @Test
    void aBallStillInTheRoomKeepsRolling() {
        InteractionPushable ball = mock(InteractionPushable.class);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(7);
        when(ball.getId()).thenReturn(42);
        when(ball.getRoomId()).thenReturn(7);
        when(room.getUserItem(42)).thenReturn(ball);

        assertTrue(KickBallAction.stillInRoom(ball, room));
    }

    @Test
    void anotherItemUnderTheSameIdIsNotTheBall() {
        InteractionPushable ball = mock(InteractionPushable.class);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(7);
        when(ball.getId()).thenReturn(42);
        when(ball.getRoomId()).thenReturn(7);
        when(room.getUserItem(42)).thenReturn(mock(InteractionPushable.class));

        assertFalse(KickBallAction.stillInRoom(ball, room));
    }
}
