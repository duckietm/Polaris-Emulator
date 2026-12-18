package polaris.hotel.communitygoals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** An expired goal takes no more votes or contributions, even while it is still marked active. */
class CommunityGoalExpiryTest {

    private static CommunityGoal goal(int expiresAt) {
        return new CommunityGoal(1, "goal", 0, new int[0], new int[0], new int[] {1}, expiresAt);
    }

    @Test
    void aGoalPastItsEndIsExpired() {
        assertTrue(CommunityGoalManager.isExpired(goal(100), 100));
        assertTrue(CommunityGoalManager.isExpired(goal(100), 101));
        assertFalse(CommunityGoalManager.isExpired(goal(100), 99));
        assertFalse(CommunityGoalManager.isExpired(goal(0), 1_000_000), "no end set");
    }

    @Test
    void votesAndContributionsAskFirst() throws Exception {
        CommunityGoalManager manager =
                org.mockito.Mockito.mock(CommunityGoalManager.class, org.mockito.Mockito.CALLS_REAL_METHODS);
        java.lang.reflect.Field active = CommunityGoalManager.class.getDeclaredField("activeGoal");
        active.setAccessible(true);
        active.set(manager, new java.util.concurrent.atomic.AtomicReference<>(goal(1)));

        // Both return before touching the database, which this test has none of.
        assertFalse(manager.vote(5, 1));
        assertFalse(manager.addContribution(5, 10));
    }
}
