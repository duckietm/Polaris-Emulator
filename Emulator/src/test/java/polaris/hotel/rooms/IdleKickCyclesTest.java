package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A custom "fall asleep" time longer than the hotel's kick time kicked visitors before they fell asleep. */
class IdleKickCyclesTest {

    @Test
    void withoutTheRoomsKickTimerTheKickComesAfterSleep() {
        int sleep = 600 * 2; // 10 minutes

        int kick = RoomCycleManager.kickCycles(sleep, false, 0, 600, 900);

        assertTrue(kick > sleep);
        assertEquals(sleep + 300, kick);
    }

    @Test
    void theHotelDefaultsAndTheRoomsOwnKickTimerStay() {
        assertEquals(900, RoomCycleManager.kickCycles(600, false, 0, 600, 900));
        assertEquals(1200, RoomCycleManager.kickCycles(1200, true, 600, 600, 900));
    }
}
