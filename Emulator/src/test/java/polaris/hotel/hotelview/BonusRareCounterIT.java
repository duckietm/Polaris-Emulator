package polaris.hotel.hotelview;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.Mockito.mock;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.database.TestDatabase;
import polaris.database.migration.MigrationRunner;
import polaris.hotel.users.UserItem;

/** Bought credits on a real database: each purchase counts once and gives its rares once. */
class BonusRareCounterIT {
    private static final int USER = 910800;
    private static HikariDataSource dataSource;

    @BeforeAll
    static void migrate() {
        if (!TestDatabase.dockerAvailable()) {
            if ("true".equalsIgnoreCase(System.getenv("CI"))) {
                fail("Docker is required in CI");
            }
            assumeTrue(false, "Docker is not available");
        }
        dataSource = TestDatabase.freshDatabase("bonus_rare");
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
        this.execute("DELETE FROM users_credit_purchases");
        this.execute("DELETE FROM users_bonus_rare");
    }

    @Test
    void oneRareForEveryHundredAndTheRestStays() throws SQLException {
        this.bought(USER, 80);
        this.assertPass(80, 0, this.counter().pass(USER, 0));

        this.bought(USER, 100);
        this.bought(USER, 45);
        this.bought(USER + 1, 500);
        this.assertPass(25, 2, this.counter().pass(USER, 0));
        this.assertPass(25, 0, this.counter().pass(USER, 0));
        assertEquals(2, this.value("SELECT rares_given FROM users_bonus_rare WHERE user_id = " + USER));
        assertEquals(1, this.value("SELECT COUNT(*) FROM users_credit_purchases"), "of the other player");

        this.assertPass(5, 1, this.counter().pass(USER, 80));
    }

    @Test
    void aHugePurchaseIsGivenInParts() throws SQLException {
        this.bought(USER, 100 * BonusRareCounter.MAX_RARES_PER_PASS + 130);
        this.assertPass(130, BonusRareCounter.MAX_RARES_PER_PASS, this.counter().pass(USER, 0));
        this.assertPass(30, 1, this.counter().pass(USER, 0));
    }

    @Test
    void creditsWaitWhileTheRareCannotBeMade() throws SQLException {
        this.bought(USER, 150);
        this.assertPass(150, 0, new BonusRareCounter(dataSource, 100, null).pass(USER, 0));
        this.assertPass(50, 1, this.counter().pass(USER, 0));

        this.bought(USER, 100);
        BonusRareCounter refuses = new BonusRareCounter(dataSource, 100, (_, _) -> null);
        assertThrows(SQLException.class, () -> refuses.pass(USER, 0));
        assertEquals(1, this.value("SELECT COUNT(*) FROM users_credit_purchases"), "nothing is lost");
        this.assertPass(50, 1, this.counter().pass(USER, 0));
    }

    private BonusRareCounter counter() {
        return new BonusRareCounter(dataSource, 100, (_, _) -> mock(UserItem.class));
    }

    private void assertPass(int credits, int rares, BonusRareCounter.Result result) {
        assertEquals(credits, result.credits());
        assertEquals(rares, result.rares().size());
    }

    private void bought(int userId, int credits) throws SQLException {
        this.execute("INSERT INTO users_credit_purchases (user_id, credits, source, created_at) VALUES (" + userId
                + ", " + credits + ", 'it', 1)");
    }

    private void execute(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement()) {
            statement.executeUpdate(sql);
        }
    }

    private int value(String sql) throws SQLException {
        try (var connection = dataSource.getConnection();
                var statement = connection.createStatement();
                var set = statement.executeQuery(sql)) {
            set.next();
            return set.getInt(1);
        }
    }
}
