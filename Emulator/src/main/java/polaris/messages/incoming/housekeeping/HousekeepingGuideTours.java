package polaris.messages.incoming.housekeeping;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.database.SqlQueries;
import polaris.messages.outgoing.housekeeping.HousekeepingListComposer;

/**
 * The guide tour history (guide_tours) for housekeeping: the sessions of one user, as helper or as newcomer, and
 * per helper how many sessions they held and how often the newcomer would recommend them.
 */
final class HousekeepingGuideTours {
    static final int LIMIT = 100;

    static final String USER_SQL = "SELECT g.ended_at, g.helper_id, g.noob_id, hu.username AS helper_name,"
            + " nu.username AS noob_name, g.recommended, g.started_at, g.messages, g.help_request"
            + " FROM guide_tours g LEFT JOIN users hu ON hu.id = g.helper_id LEFT JOIN users nu ON nu.id = g.noob_id"
            + " WHERE g.helper_id = ? OR g.noob_id = ? ORDER BY g.id DESC LIMIT " + LIMIT;

    static final String HELPERS_SQL = "SELECT g.helper_id, MAX(u.username) AS helper_name, COUNT(*) AS tours,"
            + " SUM(g.recommended = 'yes') AS yes_count, SUM(g.recommended = 'no') AS no_count,"
            + " MAX(g.ended_at) AS last_tour"
            + " FROM guide_tours g LEFT JOIN users u ON u.id = g.helper_id WHERE g.helper_id > 0"
            + " GROUP BY g.helper_id ORDER BY tours DESC, last_tour DESC LIMIT " + LIMIT;

    static final List<String> USER_COLUMNS =
            List.of("time", "role", "id", "user", "recommended", "duration", "messages", "message");
    static final List<String> HELPER_COLUMNS = List.of("id", "user", "tours", "yes", "no", "time");

    private HousekeepingGuideTours() {}

    /** The user's sessions, newest first; "id" and "user" name the other person of the session. */
    static HousekeepingListComposer user(String listKey, int userId) {
        try {
            List<List<String>> rows = SqlQueries.query(USER_SQL, rs -> userRow(rs, userId), userId, userId);
            return new HousekeepingListComposer(listKey, userId, true, "", USER_COLUMNS, rows);
        } catch (SqlQueries.DataAccessException _) {
            return HousekeepingListComposer.failure(listKey, userId, "housekeeping.list.failed");
        }
    }

    static List<String> userRow(ResultSet rs, int userId) throws SQLException {
        boolean helped = rs.getInt("helper_id") == userId;
        int startedAt = rs.getInt("started_at");
        int endedAt = rs.getInt("ended_at");
        return List.of(
                String.valueOf(endedAt),
                helped ? "helper" : "newcomer",
                String.valueOf(helped ? rs.getInt("noob_id") : rs.getInt("helper_id")),
                text(helped ? rs.getString("noob_name") : rs.getString("helper_name")),
                text(rs.getString("recommended")),
                String.valueOf(startedAt > 0 && endedAt >= startedAt ? endedAt - startedAt : 0),
                String.valueOf(rs.getInt("messages")),
                text(rs.getString("help_request")));
    }

    /** Every helper with sessions, the busiest first. */
    static HousekeepingListComposer helpers(String listKey) {
        try {
            List<List<String>> rows = SqlQueries.query(
                    HELPERS_SQL,
                    rs -> List.of(
                            String.valueOf(rs.getInt("helper_id")),
                            text(rs.getString("helper_name")),
                            String.valueOf(rs.getInt("tours")),
                            String.valueOf(rs.getInt("yes_count")),
                            String.valueOf(rs.getInt("no_count")),
                            String.valueOf(rs.getInt("last_tour"))));
            return new HousekeepingListComposer(listKey, 0, true, "", HELPER_COLUMNS, rows);
        } catch (SqlQueries.DataAccessException _) {
            return HousekeepingListComposer.failure(listKey, 0, "housekeeping.list.failed");
        }
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }
}
