package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import polaris.messages.ServerMessage;

/** A housekeeping or RCON room mute with minutes ends by itself; the owner's own mute does not. */
class RoomTimedMuteTest {

    private static Room room() {
        Room room = mock(Room.class, CALLS_REAL_METHODS);
        doNothing().when(room).sendComposer(any(ServerMessage.class));
        return room;
    }

    @Test
    void aTimedMuteIsLiftedOnceItsTimeIsUp() {
        Room room = room();
        RoomCycleManager cycle = new RoomCycleManager(room);
        room.muteUntil(10_000);

        cycle.processTimedMute(9_999);
        assertTrue(room.isMuted());

        cycle.processTimedMute(10_000);
        assertFalse(room.isMuted());
        assertEquals(0, room.getMuteEndsAtMillis());
    }

    @Test
    void aMuteWithoutATimeIsNeverLifted() {
        Room room = room();
        room.setMuted(true);

        new RoomCycleManager(room).processTimedMute(Long.MAX_VALUE);
        assertTrue(room.isMuted());
    }

    @Test
    void changingTheMuteByHandCancelsTheTimer() {
        Room room = room();
        room.muteUntil(10_000);
        room.setMuted(true);

        assertEquals(0, room.getMuteEndsAtMillis());
        new RoomCycleManager(room).processTimedMute(10_000);
        assertTrue(room.isMuted());
    }

    @Test
    void theCycleTellsTheRoomWhenTheMuteEnds() {
        Room room = room();
        RoomCycleManager cycle = new RoomCycleManager(room);
        room.muteUntil(10_000);

        cycle.processTimedMute(5_000);
        verify(room, never()).sendComposer(any(ServerMessage.class));

        cycle.processTimedMute(10_000);
        cycle.processTimedMute(15_000);
        verify(room, times(1)).sendComposer(any(ServerMessage.class));
    }
}
