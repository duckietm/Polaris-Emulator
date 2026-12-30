package polaris.hotel.hotelview;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.hotelview.BonusRareComposer;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.threading.ThreadPooling;

/**
 * The bonus rare of the hotel view as AIR's {@code BonusRarePromoWidget} describes it: one rare for every so many
 * credits bought. The website stores what a player bought in {@code users_credit_purchases}; it is taken over here at
 * the player's login and each time their hotel view asks for the bonus rare. The purchase rows, the counter and the
 * furni change in one transaction, so a purchase counts once and its rare is given once.
 *
 * <p>Off unless {@code hotelview.promotional.bought_credits.enabled} is set.
 */
public final class BonusRareCounter {
    private static final Logger LOGGER = LoggerFactory.getLogger(BonusRareCounter.class);

    public static final String ENABLED_KEY = "hotelview.promotional.bought_credits.enabled";

    /** Rares one pass gives; what is left stays on the counter for the next one. */
    static final int MAX_RARES_PER_PASS = 50;

    /** Makes one rare on the caller's connection; null when the hotel refuses it. */
    @FunctionalInterface
    interface Maker {
        UserItem make(Connection connection, int userId) throws SQLException;
    }

    /** The credits on the counter after a pass and the rares it gave. */
    record Result(int credits, List<UserItem> rares) {}

    private final DataSource dataSource;
    private final int required;
    private final Maker maker;

    /** {@code maker} is null while the hotel has no such furni: credits are counted and the rares follow later. */
    BonusRareCounter(DataSource dataSource, int required, Maker maker) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.required = Math.max(1, required);
        this.maker = maker;
    }

    public static boolean enabled() {
        return WiredPlatform.configuration() != null
                && WiredPlatform.configuration().getBoolean(ENABLED_KEY, false)
                && required() > 0;
    }

    private static int required() {
        return WiredPlatform.configuration().getInt("hotelview.promotional.points", 120);
    }

    /** Takes over what the player bought before this login. */
    public static void loggedIn(User user) {
        if (enabled()) refresh(user, 0);
    }

    /**
     * Counts what the player bought and {@code extra} credits on top, gives the rares that are due and sends the
     * player the bar, all in the background.
     */
    public static void refresh(User user, int extra) {
        if (user == null || WiredPlatform.database() == null) return;

        ThreadPooling threading = WiredPlatform.threading();

        if (threading == null) {
            run(user, extra);
        } else {
            threading.run(() -> run(user, extra));
        }
    }

    private static void run(User user, int extra) {
        int userId = user.getUserInfo().getId();

        try {
            Item rare = rare();
            ItemManager items = WiredPlatform.gameEnvironment().getItemManager();
            int required = required();
            Maker maker = rare == null
                    ? null
                    : (connection, ownerId) -> items.createItem(connection, ownerId, rare, 0, 0, "");
            Result result =
                    new BonusRareCounter(WiredPlatform.database().getDataSource(), required, maker).pass(userId, extra);

            announce(user, result.rares());

            if (user.getClient() != null) {
                int classId = rare == null
                        ? WiredPlatform.configuration().getInt("hotelview.promotional.reward.id", 0)
                        : rare.getSpriteId();
                user.getClient()
                        .sendResponse(new BonusRareComposer(
                                user,
                                new BonusRareComposer.BoughtCredits(
                                        classId, required, Math.max(0, required - result.credits()))));
            }
        } catch (SQLException | RuntimeException exception) {
            LOGGER.error("Could not count the bought credits of user {}", userId, exception);
        }
    }

    /** The furni of {@code hotelview.promotional.reward.name}, else the one with the base item id. */
    private static Item rare() {
        ItemManager items = WiredPlatform.gameEnvironment().getItemManager();
        String name = WiredPlatform.configuration().getValue("hotelview.promotional.reward.name", "");
        Item rare = name == null || name.isBlank() ? null : items.getItem(name.trim());

        if (rare == null) {
            rare = items.getItem(WiredPlatform.configuration().getInt("hotelview.promotional.reward.id", 0));
        }

        if (rare == null) LOGGER.warn("The bonus rare {} does not exist; bought credits wait for it", name);

        return rare;
    }

    private static void announce(User user, List<UserItem> rares) {
        if (rares.isEmpty()) return;

        for (UserItem rare : rares) {
            user.getInventory().getItemsComponent().addItem(rare);

            if (user.getClient() != null) user.getClient().sendResponse(new AddUserItemComposer(rare));
        }

        if (user.getClient() != null) user.getClient().sendResponse(new InventoryRefreshComposer());
    }

    Result pass(int userId, int extra) throws SQLException {
        try (Connection connection = this.dataSource.getConnection()) {
            int waiting = this.nothingToDo(connection, userId, extra);

            if (waiting >= 0) return new Result(waiting, List.of());

            connection.setAutoCommit(false);

            try {
                Result result = this.count(connection, userId, extra);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    /** The counter when no purchase waits and no rare is due, so most visits only read; -1 otherwise. */
    private int nothingToDo(Connection connection, int userId, int extra) throws SQLException {
        if (extra > 0) return -1;

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COALESCE((SELECT credits FROM users_bonus_rare WHERE user_id = ?), 0) AS credits,"
                        + " EXISTS (SELECT 1 FROM users_credit_purchases WHERE user_id = ?) AS bought")) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next() || set.getInt("bought") == 1) return -1;

                int credits = set.getInt("credits");

                return credits >= this.required && this.maker != null ? -1 : credits;
            }
        }
    }

    private Result count(Connection connection, int userId, int extra) throws SQLException {
        long credits = lockCounter(connection, userId);
        credits += takePurchases(connection, userId);
        credits += Math.max(0, extra);

        int due = this.maker == null ? 0 : (int) Math.min(MAX_RARES_PER_PASS, credits / this.required);
        List<UserItem> rares = new ArrayList<>(due);

        for (int i = 0; i < due; i++) {
            UserItem rare = this.maker.make(connection, userId);

            if (rare == null) throw new SQLException("The bonus rare was refused for user " + userId);

            rares.add(rare);
        }

        int left = (int) Math.min(Integer.MAX_VALUE, credits - (long) due * this.required);

        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE users_bonus_rare SET credits = ?, rares_given = rares_given + ?, updated_at = ?"
                        + " WHERE user_id = ?")) {
            statement.setInt(1, left);
            statement.setInt(2, due);
            statement.setInt(3, (int) (System.currentTimeMillis() / 1000L));
            statement.setInt(4, userId);
            statement.executeUpdate();
        }

        return new Result(left, rares);
    }

    private static int lockCounter(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("INSERT IGNORE INTO users_bonus_rare (user_id) VALUES (?)")) {
            statement.setInt(1, userId);
            statement.executeUpdate();
        }

        try (PreparedStatement statement =
                connection.prepareStatement("SELECT credits FROM users_bonus_rare WHERE user_id = ? FOR UPDATE")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("credits") : 0;
            }
        }
    }

    /** Removes the player's purchase rows and returns the credits in them. */
    private static long takePurchases(Connection connection, int userId) throws SQLException {
        long credits = 0;
        List<Long> ids = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id, credits FROM users_credit_purchases WHERE user_id = ? FOR UPDATE")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    ids.add(set.getLong("id"));
                    credits += Math.max(0, set.getInt("credits"));
                }
            }
        }

        if (ids.isEmpty()) return 0;

        try (PreparedStatement statement =
                connection.prepareStatement("DELETE FROM users_credit_purchases WHERE id = ?")) {
            for (long id : ids) {
                statement.setLong(1, id);
                statement.addBatch();
            }

            statement.executeBatch();
        }

        return credits;
    }
}
