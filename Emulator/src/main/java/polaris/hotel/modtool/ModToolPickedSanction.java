package polaris.hotel.modtool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.generic.alerts.ModerationCautionComposer;

/**
 * The sanctions a moderator picks by name. Each does exactly what was picked and leaves the user's place on the
 * sanction ladder alone: only {@link ModToolDefaultSanction} climbs it. All of them answer false when the sanction
 * was not applied, so the moderator can be told.
 */
public final class ModToolPickedSanction {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModToolPickedSanction.class);

    /** How long the mute of the mod tools lasts. */
    public static final int MUTE_HOURS = 1;

    private static final String FALLBACK_REASON = "Your behaviour is against the hotel rules.";

    private ModToolPickedSanction() {}

    static String defaultReason() {
        return FALLBACK_REASON;
    }

    /** Warns a user who is online. */
    public static boolean alert(User moderator, int userId, String message) {
        User user = online(userId);

        if (user == null || !ModToolManager.canModerateTarget(moderator, userId)) return false;

        warn(user, message);
        countCaution(moderator, userId, ModToolDefaultSanction.ALERT, message, 0);
        return true;
    }

    static final String OPENS_HABBO_WAY = "modtools.caution.opens_habbo_way";

    /** Warns the user, as a caution without a link when the hotel wants the client to open the Habbo Way after it. */
    static void warn(User user, String message) {
        ConfigurationManager configuration = WiredPlatform.configuration();

        if (configuration != null && configuration.getBoolean(OPENS_HABBO_WAY)) {
            user.getClient().sendResponse(new ModerationCautionComposer(message, ""));
            return;
        }

        user.alert(message);
    }

    /** Mutes a user for {@code hours} and tells them why; an offline user is muted from their next login on. */
    public static boolean mute(User moderator, int userId, String message, int hours) {
        if (!ModToolManager.canModerateTarget(moderator, userId)) return false;

        int seconds = ModToolManager.hoursToSeconds(hours);
        User user = online(userId);

        if (user == null) {
            ModToolSanctions.muteOffline(userId, seconds);
        } else {
            if (user.hasPermission(Permission.ACC_NOMUTE)) return false;

            user.mute(seconds, false);
            user.alert(message);
        }

        countCaution(moderator, userId, ModToolDefaultSanction.MUTE, message, hours);
        return true;
    }

    /** Bans the account for {@code seconds}, online or not. */
    public static boolean ban(User moderator, int userId, String message, int seconds, int topicId) {
        return ban(moderator, userId, message, seconds, topicId, ModToolBanType.ACCOUNT);
    }

    /**
     * Bans the account and the computer it last played on, and with it the accounts that are on that computer now. An
     * account whose computer is not known is banned alone: its address would take in people who share only a network.
     */
    public static boolean banWithComputer(User moderator, int userId, String message, int seconds, int topicId) {
        User user = online(userId);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(userId);
        boolean known = info != null
                && info.getMachineID() != null
                && !info.getMachineID().isEmpty();

        return ban(
                moderator, userId, message, seconds, topicId, known ? ModToolBanType.MACHINE : ModToolBanType.ACCOUNT);
    }

    private static boolean ban(
            User moderator, int userId, String message, int seconds, int topicId, ModToolBanType type) {
        List<ModToolBan> bans = WiredPlatform.gameEnvironment()
                .getModToolManager()
                .ban(userId, moderator, message, seconds, type, topicId);

        if (bans == null || bans.isEmpty()) return false;

        ModToolManager.bumpUserSettingCounter(userId, "cfh_bans");
        return true;
    }

    /** Stops a user from trading for {@code seconds}, online or not, and tells them why when they are online. */
    public static boolean tradeLock(User moderator, int userId, String message, int seconds) {
        if (!ModToolManager.canModerateTarget(moderator, userId)
                || !storeTradeLock(userId, message, ModToolManager.banExpiry(WiredPlatform.unixTimestamp(), seconds))) {
            return false;
        }

        User user = online(userId);

        if (user != null) {
            user.getUserStats().setAllowTrade(false);
            user.alert(message);
        }

        ModToolManager.bumpUserSettingCounter(userId, "tradelock_amount");
        return true;
    }

    static void countCaution(User moderator, int userId, String type, String message, int hours) {
        ModToolManager.bumpUserSettingCounter(userId, "cfh_warnings");
        ModToolManager.recordCaution(userId, moderator.getUserInfo().getId(), type, message, hours);
    }

    private static User online(int userId) {
        return WiredPlatform.gameEnvironment().getUserManager().getUser(userId);
    }

    /**
     * The sanctions row the next login reads the lock from, plus the flag itself for a user who is offline. The row
     * repeats the user's level and probation, so a trade lock does not reset the ladder.
     */
    private static boolean storeTradeLock(int userId, String reason, int lockedUntil) {
        try (Connection connection = WiredPlatform.database().getDataSource().getConnection();
                PreparedStatement block = connection.prepareStatement(
                        "UPDATE users_settings SET can_trade = '0' WHERE user_id = ? LIMIT 1");
                PreparedStatement sanction = connection.prepareStatement(TRADE_LOCK_SQL)) {
            block.setInt(1, userId);
            block.executeUpdate();
            sanction.setInt(1, userId);
            sanction.setString(2, reason);
            sanction.setInt(3, lockedUntil);
            sanction.setInt(4, userId);
            return sanction.executeUpdate() > 0;
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }
    }

    static final String TRADE_LOCK_SQL =
            "INSERT INTO sanctions (habbo_id, sanction_level, probation_timestamp, reason, trade_locked_until, is_muted, mute_duration) "
                    + "SELECT ?, COALESCE(MAX(latest.sanction_level), 0), COALESCE(MAX(latest.probation_timestamp), 0), ?, ?, 0, 0 "
                    + "FROM (SELECT sanction_level, probation_timestamp FROM sanctions WHERE habbo_id = ? ORDER BY id DESC LIMIT 1) latest";
}
