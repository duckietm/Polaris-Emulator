package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveMarketplaceTokensRconTest {
    private static GiveMarketplaceTokens.GiveMarketplaceTokensJSON payload(int userId, int amount) {
        GiveMarketplaceTokens.GiveMarketplaceTokensJSON json = new GiveMarketplaceTokens.GiveMarketplaceTokensJSON();
        json.user_id = userId;
        json.amount = amount;
        return json;
    }

    @Test
    void needsAUserAndAPositiveAmountUnderTheCeiling() {
        assertNull(GiveMarketplaceTokens.check(payload(1, 5), 1_000));
        assertEquals("invalid user", GiveMarketplaceTokens.check(payload(0, 5), 1_000));
        assertEquals("invalid amount", GiveMarketplaceTokens.check(payload(1, 0), 1_000));
        assertEquals("invalid amount", GiveMarketplaceTokens.check(payload(1, -3), 1_000));
        assertEquals("amount exceeds rcon grant ceiling", GiveMarketplaceTokens.check(payload(1, 1_001), 1_000));
    }

    @Test
    void addsThroughTheTokenServiceWithItsClamp() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveMarketplaceTokens.java"));
        String service = Files.readString(
                Path.of("src/main/java/polaris/hotel/catalog/marketplace/MarketplaceTokenService.java"));

        assertTrue(source.contains("tokens.give(info.getId(), json.amount)"), "the hotel's own token service");
        assertFalse(
                source.contains("settings().enabled()"), "tokens are given even while the hotel has them switched off");
        assertTrue(service.contains("LEAST(2147483647, tokens + VALUES(tokens))"), "the balance cannot overflow");
    }
}
