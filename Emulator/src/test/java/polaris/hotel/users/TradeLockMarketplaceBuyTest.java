package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A trade-locked player is refused at the marketplace and told why, instead of seeing a plain refresh. */
class TradeLockMarketplaceBuyTest {

    private static User user(UserStats stats) throws Exception {
        User user = mock(User.class, CALLS_REAL_METHODS);
        Field field = User.class.getDeclaredField("userStats");
        field.setAccessible(true);
        field.set(user, stats);
        return user;
    }

    private static UserStats stats(boolean tradeLocked) {
        UserStats stats = mock(UserStats.class);
        when(stats.isTradeLocked()).thenReturn(tradeLocked);
        return stats;
    }

    @Test
    void aTradeLockedBuyerIsRefused() throws Exception {
        assertTrue(user(stats(true)).refusesMarketplaceBuyWhileTradeLocked());
    }

    @Test
    void anUnlockedBuyerOrOneWithoutStatsIsNot() throws Exception {
        assertFalse(user(stats(false)).refusesMarketplaceBuyWhileTradeLocked());
        assertFalse(user(null).refusesMarketplaceBuyWhileTradeLocked());
    }

    @Test
    void theMarketplaceBuyAsksBeforeTheRefreshAnswerAndThePurchase() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/catalog/marketplace/BuyItemEvent.java"));
        int ask = source.indexOf("refusesMarketplaceBuyWhileTradeLocked()");
        int refresh = source.indexOf("MarketplaceBuyErrorComposer.REFRESH", ask);
        int buy = source.indexOf("MarketPlace.buyItem(");

        assertTrue(ask > 0, source);
        assertTrue(ask < refresh && refresh < buy, source);
    }

    @Test
    void theAlertTextIsSeededForEveryHotel() throws Exception {
        String migration = Files.readString(
                Path.of("src/main/resources/db/migration/V20261215170000__trade_lock_marketplace_buy_text.sql"));

        assertTrue(migration.contains(User.TRADE_LOCK_MARKETPLACE_BUY_TEXT), migration);
        assertTrue(migration.contains("ON DUPLICATE KEY UPDATE `value` = `value`"), migration);
    }

    @Test
    void aClosedMarketplaceTellsTheBuyerInsteadOfAnsweringSoldOut() throws Exception {
        String source = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/catalog/marketplace/BuyItemEvent.java"));
        int gate = source.indexOf("!MarketPlace.MARKETPLACE_ENABLED");
        int alert = source.indexOf("User.MARKETPLACE_DISABLED_BUY_TEXT", gate);
        int answer = source.indexOf("MarketplaceBuyErrorComposer.REFRESH", gate);
        int buy = source.indexOf("MarketPlace.buyItem(");

        assertTrue(gate > 0 && gate < alert && alert < answer && answer < buy, source);
        assertFalse(source.contains("MarketplaceBuyErrorComposer.SOLD_OUT"), source);

        String migration = Files.readString(
                Path.of("src/main/resources/db/migration/V20261215180000__marketplace_disabled_buy_text.sql"));

        assertTrue(migration.contains(User.MARKETPLACE_DISABLED_BUY_TEXT), migration);
        assertTrue(migration.contains("ON DUPLICATE KEY UPDATE `value` = `value`"), migration);
    }
}
