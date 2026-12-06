package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class MaintenanceReopenTimeTest {
    private static final ZoneId UTC = ZoneOffset.UTC;
    /** 2026-01-01 10:00:00 UTC. */
    private static final long TEN = 1_767_261_600L;

    @Test
    void reopensTheExpectedMinutesAfterClosing() {
        assertEquals(LocalTime.of(10, 15), MaintenanceMode.reopensAt(TEN, 15, TEN + 120, UTC));
    }

    @Test
    void anOverdueMaintenanceReopensTheNextMinute() {
        assertEquals(LocalTime.of(10, 31), MaintenanceMode.reopensAt(TEN, 15, TEN + 30 * 60, UTC));
    }

    @Test
    void anUnknownStartReopensTheNextMinute() {
        assertEquals(LocalTime.of(10, 1), MaintenanceMode.reopensAt(0, 15, TEN, UTC));
    }

    @Test
    void usesTheHotelTimezone() {
        assertEquals(LocalTime.of(11, 15), MaintenanceMode.reopensAt(TEN, 15, TEN, ZoneId.of("Europe/Amsterdam")));
    }
}
