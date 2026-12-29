package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.database.TestDatabase;
import polaris.database.migration.MigrationRunner;
import polaris.hotel.campaign.CampaignSchedule;
import polaris.hotel.users.User;

class PendingRewardStoreIT {
    private static final int USER = 910700;
    private static HikariDataSource dataSource;

    private final List<String> given = new ArrayList<>();
    private boolean fails;
    private PendingRewardStore store;
    private User user;

    @BeforeAll
    static void migrate() {
        if (!TestDatabase.dockerAvailable()) {
            if ("true".equalsIgnoreCase(System.getenv("CI"))) {
                fail("Docker is required in CI");
            }
            assumeTrue(false, "Docker is not available");
        }
        dataSource = TestDatabase.freshDatabase("pending_rewards");
        MigrationRunner.migrate(dataSource);
    }

    @AfterAll
    static void close() {
        if (dataSource != null) {
            dataSource.close();
        }
    }

    @BeforeEach
    void reset() throws SQLException {
        this.execute(
                "DELETE FROM users_pending_rewards", "DELETE FROM campaign_schedule", "DELETE FROM voucher_history");
        this.user = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.user.getUserInfo().getId()).thenReturn(USER);
        this.store = new PendingRewardStore(dataSource, new PendingRewardDelivery() {
            @Override
            boolean give(User receiver, PendingReward reward) {
                if (PendingRewardStoreIT.this.fails) {
                    return false;
                }
                PendingRewardStoreIT.this.given.add(reward.type() + " " + reward.extra() + " " + reward.amount());
                return true;
            }

            @Override
            Runnable create(Connection connection, User receiver, PendingReward reward) throws SQLException {
                insertMarker(connection);
                return PendingRewardStoreIT.this.fails
                        ? null
                        : () -> PendingRewardStoreIT.this.given.add("told " + reward.extra());
            }
        });
    }

    private static boolean insertMarker(Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            return statement.executeUpdate(
                            "INSERT INTO voucher_history (voucher_id, user_id, timestamp) VALUES (1, " + USER + ", 1)")
                    == 1;
        }
    }

    private List<PendingReward> rewards() {
        return List.of(
                PendingReward.points("it:1", this.user, 5, 3, true),
                new PendingReward("it:2", USER, QuestRewards.TYPE_BADGE, "ACH_X1", 1),
                new PendingReward("it:3", USER, QuestRewards.TYPE_BADGE, "", 1),
                new PendingReward("it:4", USER, QuestRewards.TYPE_FURNI, "chair_norja", 2));
    }

    @Test
    void aCrashBeforeTheHandOutIsMadeGoodAtTheNextLogin() throws SQLException {
        assertTrue(this.store.store(PendingRewardStoreIT::insertMarker, this.rewards(), 100));
        assertEquals(3, this.count("users_pending_rewards"), "an empty badge is no reward");
        assertTrue(this.given.isEmpty());

        this.store.deliverLeftovers(this.user);
        assertEquals(List.of("points 5 3", "badge ACH_X1 1", "told chair_norja"), this.given);
        assertEquals(0, this.count("users_pending_rewards"));

        this.store.deliverLeftovers(this.user);
        this.store.deliver(this.user, List.of(this.rewards().get(3)));
        assertEquals(3, this.given.size(), "nothing is given twice");
        assertEquals(2, this.count("voucher_history"), "the furni is created once");
    }

    @Test
    void theCompletionAndItsRewardsAreStoredTogetherOrNotAtAll() throws SQLException {
        assertFalse(this.store.store(_ -> false, this.rewards(), 100));
        assertThrows(
                SQLException.class,
                () -> this.store.store(
                        connection -> {
                            insertMarker(connection);
                            throw new SQLException("gone");
                        },
                        this.rewards(),
                        100));
        PendingReward twice = this.rewards().getFirst();
        assertThrows(
                SQLException.class,
                () -> this.store.store(PendingRewardStoreIT::insertMarker, List.of(twice, twice), 100));
        assertEquals(0, this.count("users_pending_rewards"));
        assertEquals(0, this.count("voucher_history"));
    }

    @Test
    void aRewardThatFailsIsKeptAndNotTriedForEver() throws SQLException {
        this.store.store(PendingRewardStoreIT::insertMarker, this.rewards(), 100);
        this.fails = true;
        this.store.deliver(this.user, this.rewards());
        assertEquals(3, this.store.read(USER).size());
        assertEquals(1, this.count("voucher_history"), "the half-made furni is rolled back");

        for (int login = 1; login < PendingRewardStore.MAX_ATTEMPTS; login++) {
            this.store.deliverLeftovers(this.user);
        }
        assertTrue(this.store.read(USER).isEmpty());
        assertEquals(3, this.count("users_pending_rewards"), "the rows stay for the staff");
    }

    @Test
    void theCampaignScheduleIsReadFromItsTable() throws SQLException {
        this.execute("INSERT INTO campaign_schedule (code, starts_at, ends_at) VALUES ('xmas', 100, 200)");
        try (Connection connection = dataSource.getConnection()) {
            assertEquals(
                    new CampaignSchedule.Window(100, 200),
                    CampaignSchedule.load(connection).apply("xmas", 0, 0));
        }
    }

    private void execute(String... statements) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement()) {
            for (String sql : statements) {
                statement.execute(sql);
            }
        }
    }

    private int count(String table) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                Statement statement = connection.createStatement();
                ResultSet set = statement.executeQuery("SELECT COUNT(*) FROM " + table)) {
            set.next();
            return set.getInt(1);
        }
    }
}
