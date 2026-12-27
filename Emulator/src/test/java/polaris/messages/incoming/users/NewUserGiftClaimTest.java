package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.users.UserStats;

/**
 * The welcome gift is taken once per account: the claim is a guarded write to a column of its own, made before the
 * gift is handed over. The index the client sends is a position in the offer, not a gift id.
 */
class NewUserGiftClaimTest {

    private static final Path SOURCE =
            Path.of("src/main/java/polaris/messages/incoming/users/PickNewUserGiftEvent.java");

    @Test
    void theClaimIsPersistedBeforeTheGiftIsGiven() throws Exception {
        String source = Files.readString(SOURCE);
        String stats = Files.readString(Path.of("src/main/java/polaris/hotel/users/UserStats.java"));

        int persist = source.indexOf("if (!user.getUserStats().claimNuxReward()) return;");
        int give = source.indexOf("gift.give(user)");

        assertTrue(persist > 0 && give > 0, source);
        assertTrue(persist < give, "the claim is written before the gift is handed over");
        assertTrue(
                stats.contains("SET nux_reward = 1 WHERE user_id = ? AND nux_reward = 0"),
                "only the write that changes the row takes the gift");
        assertTrue(
                stats.contains("nux_reward = GREATEST(nux_reward, ?)"),
                "a later save of older values cannot give the gift back");
    }

    @Test
    void aTakenGiftIsRefusedWithoutAskingTheDatabase() {
        UserStats stats = mock(UserStats.class, CALLS_REAL_METHODS);
        stats.nuxReward = true;

        assertFalse(stats.claimNuxReward());
    }

    @Test
    void theIndexIsBoundedByWhatTheOfferSent() throws Exception {
        String source = Files.readString(SOURCE);

        assertTrue(source.contains("getNewUserGifts()"), "the index is resolved against the offered list");
        assertTrue(
                source.contains("index < 0 || index >= gifts.size()"),
                "an index outside the offer must be refused:\n" + source);
        assertTrue(!source.contains("getNewUserGift(index + 1)"), "the index is a position, not a gift id");
    }
}
