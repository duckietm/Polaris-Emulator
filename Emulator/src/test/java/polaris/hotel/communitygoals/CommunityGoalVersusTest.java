package polaris.hotel.communitygoals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** What AIR's CommunityGoalVsModeWidget reads: levels -3..3, and the sign of the remaining score as the side. */
class CommunityGoalVersusTest {

    private static CommunityGoal versus(int voteLead) {
        return new CommunityGoal(
                1, "vs", 999, new int[] {10, 30, 60}, new int[0], new int[] {1, 2}, 0, voteLead, "credits");
    }

    private static CommunityGoal tiered(int totalScore, String source) {
        return new CommunityGoal(1, "goal", totalScore, new int[] {10, 30, 60}, new int[0], new int[0], 0, 0, source);
    }

    private static void assertMeter(CommunityGoal goal, int level, int remaining, int percent) {
        assertEquals(level, goal.highestAchievedLevel(), "level");
        assertEquals(remaining, goal.scoreRemainingUntilNextLevel(), "remaining");
        assertEquals(percent, goal.percentCompletionTowardsNextLevel(), "percent");
    }

    @Test
    void theNeedleLeansToTheSideThatLeads() {
        assertMeter(versus(0), 0, 10, 0);
        assertMeter(versus(5), 0, 5, 50);
        assertMeter(versus(-5), 0, -5, 50);
        assertMeter(versus(20), 1, 10, 50);
        assertMeter(versus(-20), -1, -10, 50);
        assertMeter(versus(60), 3, 0, 0);
        assertMeter(versus(-60), -3, 0, 0);
    }

    @Test
    void aTieredGoalStillFollowsItsTotal() {
        assertMeter(tiered(0, ""), 0, 10, 0);
        assertMeter(tiered(20, ""), 1, 10, 50);
        assertMeter(tiered(60, ""), 3, 0, 100);
        assertMeter(new CommunityGoal(1, "goal", 20, new int[] {10, 30}, new int[0], new int[0], 0), 1, 10, 50);
    }

    @Test
    void shopCreditsCountOnlyWhereTheGoalAsksForThem() {
        assertTrue(tiered(0, "credits").countsShopCredits());
        assertFalse(tiered(0, "").countsShopCredits());
        assertFalse(versus(0).countsShopCredits(), "a versus goal only counts votes");
    }
}
