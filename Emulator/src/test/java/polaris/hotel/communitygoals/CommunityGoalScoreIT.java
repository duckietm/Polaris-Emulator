package polaris.hotel.communitygoals;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;
import polaris.database.TestDatabase;
import polaris.database.migration.MigrationRunner;

/** Votes and shop credits on a real database: the player's score, the total and the needle move together. */
class CommunityGoalScoreIT {
    private static HikariDataSource dataSource;

    private MockedStatic<Emulator> emulator;

    @BeforeAll
    static void migrate() {
        if (!TestDatabase.dockerAvailable()) {
            if ("true".equalsIgnoreCase(System.getenv("CI"))) {
                fail("Docker is required in CI");
            }
            assumeTrue(false, "Docker is not available");
        }
        dataSource = TestDatabase.freshDatabase("community_goal_score");
        MigrationRunner.migrate(dataSource);
    }

    @AfterAll
    static void close() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @BeforeEach
    void open() throws SQLException {
        this.execute("DELETE FROM community_goals");
        this.execute("DELETE FROM community_goal_votes");
        this.execute("DELETE FROM community_goal_contributions");
        Database database = mock(Database.class);
        when(database.getDataSource()).thenReturn(dataSource);
        this.emulator = mockStatic(Emulator.class);
        this.emulator.when(Emulator::getDatabase).thenReturn(database);
        this.emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1000);
    }

    @AfterEach
    void stop() {
        this.emulator.close();
    }

    @Test
    void aVoteCountsOnceAndMovesTheNeedleToItsSide() throws SQLException {
        this.goal("1,2", "credits");
        CommunityGoalManager manager = new CommunityGoalManager();

        assertTrue(manager.vote(1, 1));
        assertFalse(manager.vote(1, 2), "one vote per player");
        assertFalse(manager.vote(2, 3), "no such option");
        assertEquals(1, manager.getProgress(1).personalContributionScore());
        assertEquals(-9, manager.getProgress(1).scoreRemainingUntilNextLevel());

        assertTrue(manager.vote(2, 2));
        assertTrue(manager.vote(3, 2));
        assertEquals(3, manager.getProgress(1).communityTotalScore());
        assertEquals(9, manager.getProgress(1).scoreRemainingUntilNextLevel());
        assertEquals(10, manager.getProgress(1).percentCompletionTowardsNextLevel());

        manager.addShopCredits(1, 50);
        assertEquals(1, manager.getProgress(1).personalContributionScore(), "a versus goal only counts votes");
    }

    @Test
    void shopCreditsCountAndARefundTakesThemBack() throws SQLException {
        this.goal("", "credits");
        CommunityGoalManager manager = new CommunityGoalManager();

        manager.addShopCredits(1, 25);
        manager.addShopCredits(2, 5);
        assertEquals(30, manager.getProgress(1).communityTotalScore());
        assertEquals(2, manager.getProgress(1).communityHighestAchievedLevel());
        assertEquals(2, manager.getProgress(2).personalContributionRank());

        manager.addShopCredits(1, -25);
        manager.addShopCredits(2, -100);
        assertEquals(5, manager.getProgress(1).communityTotalScore());
        assertEquals(0, manager.getProgress(1).personalContributionScore());
        assertEquals(5, manager.getProgress(2).personalContributionScore(), "never below what was counted");
    }

    @Test
    void aGoalWithoutTheSourceIgnoresShopCredits() throws SQLException {
        this.goal("", "");
        CommunityGoalManager manager = new CommunityGoalManager();

        manager.addShopCredits(1, 25);
        assertEquals(0, manager.getProgress(1).communityTotalScore());
        assertTrue(manager.addContribution(1, 25), "a plugin still can");
        assertEquals(25, manager.getProgress(1).communityTotalScore());
    }

    private void goal(String voteOptions, String source) throws SQLException {
        this.execute("INSERT INTO community_goals (code, active, level_thresholds, vote_options, contribution_source)"
                + " VALUES ('it', 1, '10,30,60', '" + voteOptions + "', '" + source + "')");
    }

    private void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }
}
