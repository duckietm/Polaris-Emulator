package polaris.hotel.items;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.items.ChestNotificationComposer;
import polaris.threading.ThreadPooling;

/**
 * What happened to a player's storage chests while they were away: the last {@link #KEPT} notifications, told once at
 * their next login. Everything here runs on the persistence pool, never on the thread the chest was used on.
 */
public final class ChestNotificationInbox {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChestNotificationInbox.class);

    /** How many notifications wait for a player; an older one makes place for a newer one. */
    public static final int KEPT = 5;

    private static final int MAX_TEXT = 64;

    /** One notification. The room is 0 when it is not known. */
    public record Entry(int chestId, int roomId, int reason, String chestName, String actorName, int amount) {
        public ChestNotificationComposer compose() {
            return new ChestNotificationComposer(
                    this.chestId, this.reason, this.chestName, this.actorName, this.amount, this.roomId);
        }
    }

    private ChestNotificationInbox() {}

    /** Keeps a notification for an owner who is not in the hotel. */
    public static void store(int ownerId, Entry entry) {
        run(ownerId, connection -> insert(connection, ownerId, entry));
    }

    /** Tells a player who just logged in what they missed. */
    public static void deliver(User user) {
        int ownerId = user.getUserInfo().getId();
        run(ownerId, connection -> {
            if (user.getClient() == null) return;

            for (Entry entry : claim(connection, ownerId)) {
                if (user.getClient() != null) user.getClient().sendResponse(entry.compose());
            }
        });
    }

    private interface Work {
        void with(Connection connection) throws SQLException;
    }

    private static void run(int ownerId, Work work) {
        ThreadPooling threading = WiredPlatform.threading();
        Database database = WiredPlatform.database();
        if (threading == null || database == null) return;

        threading.runPersistence(() -> {
            try (Connection connection = database.getDataSource().getConnection()) {
                work.with(connection);
            } catch (SQLException | RuntimeException e) {
                LOGGER.error("Chest notifications of user {} failed", ownerId, e);
            }
        });
    }

    static void insert(Connection connection, int ownerId, Entry entry) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("INSERT INTO wired_chest_notifications "
                + "(owner_id, chest_id, room_id, reason, chest_name, actor_name, amount, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, UNIX_TIMESTAMP())")) {
            statement.setInt(1, ownerId);
            statement.setInt(2, entry.chestId());
            statement.setInt(3, entry.roomId());
            statement.setInt(4, entry.reason());
            statement.setString(5, bound(entry.chestName()));
            statement.setString(6, bound(entry.actorName()));
            statement.setInt(7, entry.amount());
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM wired_chest_notifications "
                + "WHERE owner_id = ? AND id <= (SELECT id FROM (SELECT id FROM wired_chest_notifications "
                + "WHERE owner_id = ? ORDER BY id DESC LIMIT 1 OFFSET ?) AS newest)")) {
            statement.setInt(1, ownerId);
            statement.setInt(2, ownerId);
            statement.setInt(3, KEPT);
            statement.executeUpdate();
        }
    }

    /**
     * Takes the waiting notifications, oldest first. They are gone once this returns, so two logins at once never tell
     * the same one twice. A room that was deleted meanwhile reads as 0.
     */
    static List<Entry> claim(Connection connection, int ownerId) throws SQLException {
        List<Entry> entries = new ArrayList<>();
        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT n.chest_id, n.reason, n.chest_name, n.actor_name, n.amount, "
                            + "COALESCE((SELECT r.id FROM rooms r WHERE r.id = n.room_id), 0) AS room "
                            + "FROM wired_chest_notifications n WHERE n.owner_id = ? ORDER BY n.id DESC LIMIT ? "
                            + "FOR UPDATE")) {
                statement.setInt(1, ownerId);
                statement.setInt(2, KEPT);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        entries.addFirst(new Entry(
                                set.getInt("chest_id"),
                                set.getInt("room"),
                                set.getInt("reason"),
                                set.getString("chest_name"),
                                set.getString("actor_name"),
                                set.getInt("amount")));
                    }
                }
            }

            if (!entries.isEmpty()) {
                try (PreparedStatement statement =
                        connection.prepareStatement("DELETE FROM wired_chest_notifications WHERE owner_id = ?")) {
                    statement.setInt(1, ownerId);
                    statement.executeUpdate();
                }
            }
            connection.commit();
            return entries;
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    private static String bound(String text) {
        if (text == null) return "";
        return text.length() > MAX_TEXT ? text.substring(0, MAX_TEXT) : text;
    }
}
