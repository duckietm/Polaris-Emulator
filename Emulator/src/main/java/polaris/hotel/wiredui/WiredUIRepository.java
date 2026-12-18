package polaris.hotel.wiredui;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.threading.ThreadPooling;

/**
 * Keeps a Wired UI furni's configuration in its {@code items.wired_data}, as the wired boxes keep theirs. The write
 * runs on the shared pool; a save older than the last one written for that furni is dropped.
 */
final class WiredUIRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger(WiredUIRepository.class);
    private static final String SAVE_SQL = "UPDATE items SET wired_data = ? WHERE id = ?";

    private WiredUIRepository() {}

    /** Writes {@code json} for the furni, unless a newer version was written first. */
    static void save(int itemId, String json, long version, VersionGate gate) {
        Runnable write = () -> {
            synchronized (gate) {
                if (!gate.mayWrite(version)) return;
                Database database = WiredPlatform.database();
                if (database == null) return;
                try (Connection connection = database.getDataSource().getConnection();
                        PreparedStatement statement = connection.prepareStatement(SAVE_SQL)) {
                    statement.setString(1, json);
                    statement.setInt(2, itemId);
                    statement.executeUpdate();
                    gate.written(version);
                } catch (SQLException | RuntimeException e) {
                    LOGGER.error("Failed to save the Wired UI configuration of furni {}", itemId, e);
                }
            }
        };
        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) {
            threading.run(write);
        } else {
            write.run();
        }
    }

    /** The last version of one furni's configuration written to the database. */
    interface VersionGate {
        boolean mayWrite(long version);

        void written(long version);
    }
}
