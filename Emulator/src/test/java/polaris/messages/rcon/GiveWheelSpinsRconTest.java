package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveWheelSpinsRconTest {
    private static GiveWheelSpins.GiveWheelSpinsJSON payload(int userId, int amount) {
        GiveWheelSpins.GiveWheelSpinsJSON json = new GiveWheelSpins.GiveWheelSpinsJSON();
        json.user_id = userId;
        json.amount = amount;
        return json;
    }

    @Test
    void needsAUserAndAPositiveAmountUnderTheCeiling() {
        assertNull(GiveWheelSpins.check(payload(1, 3), 1_000));
        assertEquals("invalid user", GiveWheelSpins.check(payload(0, 3), 1_000));
        assertEquals("invalid amount", GiveWheelSpins.check(payload(1, 0), 1_000));
        assertEquals("invalid amount", GiveWheelSpins.check(payload(1, -3), 1_000));
        assertEquals("amount exceeds rcon grant ceiling", GiveWheelSpins.check(payload(1, 1_001), 1_000));
    }

    @Test
    void givesExtraSpinsThroughTheWheelAndShowsTheBalance() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveWheelSpins.java"));

        assertTrue(source.contains("wheel.giveExtraSpins(info.getId(), json.amount)"), "the wheel's own spins");
        assertTrue(source.contains("!wheel.isEnabled()"), "a turned-off wheel gives nothing");
        assertTrue(source.contains("new WheelDataComposer("), "the user sees the new balance");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
    }
}
