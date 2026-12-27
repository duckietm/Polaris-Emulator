package polaris.hotel.items;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.rooms.RoomTrade;
import polaris.hotel.users.User;

/** What the hotel decides about storage chests, from {@code emulator_settings}. */
public final class ChestPolicy {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChestPolicy.class);

    public static final String OWN_CHESTS_ONLY = "wired.chests.own_chests_only";
    public static final String WITHDRAW_OWNER_ONLY = "wired.chests.withdraw_owner_only";
    public static final String OWNER_TRADE_LOCK = "wired.chests.owner_trade_lock";
    public static final String UPGRADE_COST_CREDITS = "wired.chests.upgrade_cost_credits";
    public static final String UPGRADE_COST_DIAMONDS = "wired.chests.upgrade_cost_diamonds";

    /** AIR {@code wired_transactions.notification.fail.9}: the owner of the chest cannot trade. */
    public static final int CHEST_OWNER_CANT_TRADE = 9;

    private ChestPolicy() {}

    /** Whether Initiate Transaction uses the chests of its own owner only, as the give boxes always do. */
    public static boolean ownChestsOnly() {
        return flag(OWN_CHESTS_ONLY, false);
    }

    /**
     * Whether only the owner takes something out of this chest. AIR reads a chest without a lock, one that does not
     * answer wired, as locked for everyone else.
     */
    public static boolean isWithdrawOwnerOnly(InteractionWiredChest chest) {
        return !chest.answersWired() && flag(WITHDRAW_OWNER_ONLY, true);
    }

    public static int upgradeCostCredits(int fallback) {
        return cost(UPGRADE_COST_CREDITS, fallback);
    }

    public static int upgradeCostDiamonds(int fallback) {
        return cost(UPGRADE_COST_DIAMONDS, fallback);
    }

    /** Whether the hotel refuses a contract on these chests because one of their owners may not trade. */
    public static boolean refusesOwnersOf(Collection<InteractionWiredChest> chests) {
        if (!flag(OWNER_TRADE_LOCK, false)) return false;

        Map<Integer, InteractionWiredChest> byOwner = new HashMap<>();
        for (InteractionWiredChest chest : chests) byOwner.putIfAbsent(chest.getUserId(), chest);
        for (InteractionWiredChest chest : byOwner.values()) {
            User owner = chest.owner();
            boolean trades = owner != null && owner.getUserStats() != null
                    ? owner.getUserStats().allowTrade()
                    : allowsTradeOffline(chest.getUserId());
            if (!trades) return true;
        }
        return false;
    }

    /** As the next login would decide it: a lock that ran out while the owner was away no longer counts. */
    private static boolean allowsTradeOffline(int userId) {
        Database database = WiredPlatform.database();
        if (database == null) return true;

        try (Connection connection = database.getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT us.can_trade, us.perk_trade, COALESCE((SELECT MAX(s.trade_locked_until) FROM sanctions s "
                                + "WHERE s.habbo_id = us.user_id), 0) AS locked_until "
                                + "FROM users_settings us WHERE us.user_id = ? LIMIT 1")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return true;

                boolean perk = !(AchievementManager.TALENTTRACK_ENABLED && RoomTrade.TRADING_REQUIRES_PERK)
                        || "1".equals(set.getString("perk_trade"));
                return perk
                        && allowsTrade(
                                "1".equals(set.getString("can_trade")),
                                set.getInt("locked_until"),
                                WiredPlatform.unixTimestamp());
            }
        } catch (SQLException e) {
            LOGGER.error("Could not read whether chest owner {} may trade", userId, e);
            return true;
        }
    }

    static boolean allowsTrade(boolean canTrade, int lockedUntil, int now) {
        return lockedUntil > 0 ? lockedUntil <= now : canTrade;
    }

    private static int cost(String key, int fallback) {
        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration == null ? fallback : Math.max(0, configuration.getInt(key, fallback));
    }

    private static boolean flag(String key, boolean fallback) {
        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration == null ? fallback : configuration.getBoolean(key, fallback);
    }
}
