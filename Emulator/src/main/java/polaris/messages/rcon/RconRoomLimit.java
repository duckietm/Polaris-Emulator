package polaris.messages.rcon;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.Emulator;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.subscriptions.Subscription;

/**
 * The room limit of an offline user, read from the database: the rooms they own against the limit an online user
 * would have (Habbo Club and rank included). Online users are checked by the room commands themselves.
 */
final class RconRoomLimit {
    static final String COUNT_ROOMS_SQL = "SELECT COUNT(*) FROM rooms WHERE owner_id = ?";
    static final String ACTIVE_CLUB_SQL =
            "SELECT 1 FROM users_subscriptions WHERE user_id = ? AND subscription_type = ? "
                    + "AND active = 1 AND timestamp_start + duration > ? LIMIT 1";

    private RconRoomLimit() {}

    /** Whether the offline user already owns the most rooms they may have. */
    static boolean offlineLimitReached(UserInfo info) throws SQLException {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            return reached(connection, info, Emulator.getIntUnixTimestamp());
        }
    }

    static boolean reached(Connection connection, UserInfo info, int now) throws SQLException {
        int owned;
        try (PreparedStatement statement = connection.prepareStatement(COUNT_ROOMS_SQL)) {
            statement.setInt(1, info.getId());
            try (ResultSet set = statement.executeQuery()) {
                owned = set.next() ? set.getInt(1) : 0;
            }
        }

        boolean club;
        try (PreparedStatement statement = connection.prepareStatement(ACTIVE_CLUB_SQL)) {
            statement.setInt(1, info.getId());
            statement.setString(2, Subscription.CLUB);
            statement.setInt(3, now);
            try (ResultSet set = statement.executeQuery()) {
                club = set.next();
            }
        }

        return owned >= RankLimits.rooms(club, info.getRank());
    }
}
