package polaris.hotel.users;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;

/**
 * What a block keeps away besides chat, room entry and friend requests: trades, gifts and mentions, as the official
 * block question promises. Only with {@link #SETTING} on.
 */
public final class UserBlockRules {
    public static final String SETTING = "hotel.blocked.users.refuse.contact.enabled";

    private static final Logger LOGGER = LoggerFactory.getLogger(UserBlockRules.class);

    private UserBlockRules() {}

    /** Whether blocked players are refused contact in this hotel. */
    public static boolean enabled() {
        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration != null && configuration.getBoolean(SETTING, false);
    }

    /** Whether this online player refuses contact from the other, whom they blocked. */
    public static boolean refusesContact(User receiver, int senderId) {
        return enabled() && receiver != null && receiver.getUserStats().userBlocked(senderId);
    }

    /** The same for a receiver who may be offline: {@code receiver} is null then and the stored list is read. */
    public static boolean refusesContact(User receiver, int receiverId, int senderId) {
        if (receiver != null) return refusesContact(receiver, senderId);
        if (!enabled()) return false;

        try (Connection connection = WiredPlatform.database().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT 1 FROM users_blocked WHERE user_id = ? AND target_id = ? LIMIT 1")) {
            statement.setInt(1, receiverId);
            statement.setInt(2, senderId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next();
            }
        } catch (SQLException e) {
            LOGGER.error("Could not read the block list of user {}", receiverId, e);
            return false;
        }
    }
}
