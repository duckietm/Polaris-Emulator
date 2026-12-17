package polaris.hotel.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** ":perm rank bob 7 600w" used to end before it was given: now plus 600 weeks wrapped past the int range. */
class PermissionCommandExpiryTest {

    @Test
    void aLongDurationStillEndsInTheFuture() {
        int now = 1_800_000_000;
        int sixHundredWeeks = 600 * 7 * 24 * 3600;

        assertTrue(PermissionCommand.expiresAt(now, sixHundredWeeks) > now);
        assertEquals(Integer.MAX_VALUE, PermissionCommand.expiresAt(now, Integer.MAX_VALUE / 2));
    }

    @Test
    void aShortDurationIsNowPlusIt() {
        assertEquals(1_800_003_600, PermissionCommand.expiresAt(1_800_000_000, 3600));
    }
}
