package polaris.messages.incoming.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolSanctions;

/**
 * A sanctioned mute added its length in seconds to the current time in milliseconds, then
 * divided by a thousand: a one-hour mute ended after about three and a half seconds.
 */
class SanctionMuteLengthTest {

    private static final Path SOURCE =
            Path.of("src/main/java/polaris/messages/incoming/modtool/ModToolSanctionMuteEvent.java");

    @Test
    void theMuteEndIsHoursFromNowInSeconds() throws Exception {
        String source = Files.readString(SOURCE);

        assertTrue(
                source.contains("ModToolManager.hoursToSeconds(muteHours)"),
                "the length is converted to seconds once:\n" + source);
        assertFalse(source.contains("System.currentTimeMillis()"), "and never mixed with milliseconds");
    }

    @Test
    void anHourIsThirtySixHundredSeconds() {
        int now = 1_800_000_000;

        assertEquals(3600, ModToolManager.banExpiry(now, ModToolManager.hoursToSeconds(1)) - now);
        assertEquals(
                Integer.MAX_VALUE, ModToolManager.banExpiry(now, ModToolManager.hoursToSeconds(Integer.MAX_VALUE)));
    }

    @Test
    void aMissingSanctionLevelDoesNotThrow() throws Exception {
        String source = Files.readString(SOURCE);

        assertTrue(source.contains("applied == null ?"), "an unknown level is handled, not dereferenced");
        assertEquals(0, ModToolSanctions.muteHours(null));
        assertEquals(0, ModToolSanctions.appliedHours(null, 0));
    }
}
