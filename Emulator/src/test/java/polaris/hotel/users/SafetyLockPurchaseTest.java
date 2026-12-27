package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.catalog.CatalogPaymentService;

/** A player whose account has the safety lock on buys nothing, whatever the way in. */
class SafetyLockPurchaseTest {

    private static User user(boolean locked) throws Exception {
        User user = mock(User.class, CALLS_REAL_METHODS);
        UserStats stats = mock(UserStats.class);
        stats.safetyLocked = locked;
        set(user, "userStats", stats);
        set(user, "userInfo", new UserInfo(7, 0));
        return user;
    }

    private static void set(User user, String name, Object value) throws Exception {
        Field field = User.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(user, value);
    }

    @Test
    void lockedAccountIsRefusedByEveryWalletTaker() throws Exception {
        User user = user(true);

        assertTrue(user.refusesPurchaseWhileSafetyLocked());
        assertFalse(user.tryTakeCredits(10, "test", "op-1", 7));
        assertFalse(user.tryTakePoints(5, 10, "test", "op-2", 7));
        assertFalse(CatalogPaymentService.tryTake(user, 10, 5, 10));
        assertFalse(CatalogPaymentService.tryTake(user, 0, 0, 0));
    }

    @Test
    void unlockedAccountIsNotRefused() throws Exception {
        assertFalse(user(false).refusesPurchaseWhileSafetyLocked());
    }

    @Test
    void purchaseEntriesWithoutTheWalletAskToo() throws Exception {
        String root = "src/main/java/polaris/messages/incoming/";
        for (String file : new String[] {
            "catalog/CatalogBuyItemEvent.java",
            "catalog/CatalogBuyItemAsGiftEvent.java",
            "catalog/marketplace/BuyItemEvent.java",
            "catalog/marketplace/BuyMarketplaceTokensEvent.java",
            "catalog/marketplace/BuyNftMarketplaceOfferEvent.java",
            "catalog/recycler/RecycleEvent.java",
            "habbicons/HabbiconRequestEvent.java",
            "rooms/items/ChestUpgradeCapacityEvent.java"
        }) {
            assertTrue(
                    Files.readString(Path.of(root + file)).contains("refusesPurchaseWhileSafetyLocked()"),
                    file + " must refuse a safety-locked buyer");
        }
    }
}
