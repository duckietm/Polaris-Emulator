package polaris.hotel.users;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.ConfigurationManager;

/**
 * Buying a name change with credits. What is bought is the same permission the hotel grants for free
 * ({@code allow_name_change}): the name itself is then picked and checked in the usual name change window. Off unless
 * {@value #ENABLED_KEY} is on; {@value #PRICE_KEY} is the price and {@value #COOLDOWN_KEY} the days that must pass
 * after a name change before the next one can be bought.
 */
public final class PaidNameChange {
    public static final int OK = 0;
    public static final int DISABLED = 1;
    public static final int COOLDOWN = 2;
    public static final int NOT_ENOUGH_CREDITS = 3;
    public static final int ALREADY_ALLOWED = 4;
    public static final int FAILED = 5;

    public static final String ENABLED_KEY = "users.name_change.paid.enabled";
    public static final String PRICE_KEY = "users.name_change.paid.credits";
    public static final String COOLDOWN_KEY = "users.name_change.paid.cooldown_days";

    /** The price the client is told while paid name changes are off. */
    public static final int NOT_OFFERED = -1;

    private static final int DAY = 86_400;
    private static final Logger LOGGER = LoggerFactory.getLogger(PaidNameChange.class);

    private PaidNameChange() {}

    /** What a name change costs, or {@link #NOT_OFFERED}. */
    public static int price(ConfigurationManager config) {
        if (config == null || !config.getBoolean(ENABLED_KEY, false)) return NOT_OFFERED;
        return Math.max(0, config.getInt(PRICE_KEY, 0));
    }

    public static int cooldownDays(ConfigurationManager config) {
        return config == null ? 0 : Math.max(0, config.getInt(COOLDOWN_KEY, 30));
    }

    /** Whole days, rounded up, until a name change made at {@code lastChange} allows the next; 0 when it does now. */
    public static int daysLeft(int lastChange, int now, int cooldownDays) {
        if (lastChange <= 0 || cooldownDays <= 0) return 0;

        long remaining = (long) lastChange + (long) cooldownDays * DAY - now;
        return remaining <= 0 ? 0 : (int) ((remaining + DAY - 1) / DAY);
    }

    /**
     * Buys a name change: refused while off, while one is already allowed or during the cooldown; then charged, and
     * the credits given back when the permission could not be stored.
     */
    public static int buy(
            int price,
            int daysLeft,
            boolean alreadyAllowed,
            IntPredicate charge,
            IntConsumer refund,
            BooleanSupplier grant) {
        if (price < 0) return DISABLED;
        if (alreadyAllowed) return ALREADY_ALLOWED;
        if (daysLeft > 0) return COOLDOWN;
        if (price > 0 && !charge.test(price)) return NOT_ENOUGH_CREDITS;

        if (!grant.getAsBoolean()) {
            if (price > 0) refund.accept(price);
            return FAILED;
        }

        return OK;
    }

    /** When the user last changed their name (unix seconds), 0 for never or when the log cannot be read. */
    public static int lastChange(DataSource dataSource, int userId) {
        if (dataSource == null || userId <= 0) return 0;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT MAX(timestamp) FROM namechange_log WHERE user_id = ?")) {
            statement.setInt(1, userId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Could not read the name changes of user {}", userId, e);
            return 0;
        }
    }

    /** Stores that the user may change their name, so a bought change survives a disconnect. */
    public static boolean storeAllowed(DataSource dataSource, int userId) {
        if (dataSource == null || userId <= 0) return false;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET allow_name_change = '1' WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, userId);
            return statement.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Could not allow a name change for user {}", userId, e);
            return false;
        }
    }
}
