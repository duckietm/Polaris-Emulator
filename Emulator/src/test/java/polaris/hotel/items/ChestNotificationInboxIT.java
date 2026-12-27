package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import org.junit.jupiter.api.Test;
import polaris.database.TestDatabase;
import polaris.database.migration.MigrationRunner;

/** The notifications that wait for a chest owner: the last five, in order, told once. */
class ChestNotificationInboxIT {
    @Test
    void theLastFiveWaitInOrderAndAreTakenOnce() throws Exception {
        requireDocker();
        try (HikariDataSource dataSource = TestDatabase.freshDatabase("chest_notifications")) {
            MigrationRunner.migrate(dataSource);
            try (Connection connection = dataSource.getConnection()) {
                for (int amount = 1; amount <= 7; amount++) {
                    ChestNotificationInbox.insert(
                            connection, 7, new ChestNotificationInbox.Entry(60, 987654, 1, "Shop", "Bob", amount));
                }
                ChestNotificationInbox.insert(
                        connection, 8, new ChestNotificationInbox.Entry(61, 0, 4, null, null, 99));

                var waiting = ChestNotificationInbox.claim(connection, 7);
                assertEquals(
                        java.util.List.of(3, 4, 5, 6, 7),
                        waiting.stream()
                                .map(ChestNotificationInbox.Entry::amount)
                                .toList());
                assertEquals(0, waiting.getFirst().roomId(), "a room that is gone is not named");
                assertTrue(ChestNotificationInbox.claim(connection, 7).isEmpty());
                assertEquals(1, ChestNotificationInbox.claim(connection, 8).size());
            }
        }
    }

    private static void requireDocker() {
        if (!TestDatabase.dockerAvailable()) {
            if ("true".equalsIgnoreCase(System.getenv("CI"))) {
                throw new AssertionError("Docker/Testcontainers is required in CI");
            }
            assumeTrue(false, "Docker/Testcontainers not available - skipping DB integration test");
        }
    }
}
