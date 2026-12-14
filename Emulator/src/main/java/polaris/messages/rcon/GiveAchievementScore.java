package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.earnings.EarningsCategory;
import polaris.hotel.earnings.EarningsNotifications;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.users.UserAchievementScoreComposer;

/**
 * Adds achievement score to a user, online or offline (a CMS game reward), as the wired "give experience" effect adds
 * it. An online user sees the new score at once and it is saved straight away; an offline user has it at the next
 * login. The score stops at the largest int. To lower a score, use updateuser.
 */
public class GiveAchievementScore extends RCONMessage<GiveAchievementScore.GiveAchievementScoreJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveAchievementScore.class);

    /** The most one call may add, unless {@code rcon.giveachievementscore.max_amount} says otherwise. */
    static final int DEFAULT_MAX_AMOUNT = UpdateUser.DEFAULT_MAX_ACHIEVEMENT_SCORE_DELTA;

    public GiveAchievementScore() {
        super(GiveAchievementScoreJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveAchievementScoreJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(Emulator.getConfig()
                .getValue("rcon.giveachievementscore.max_amount", String.valueOf(DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        User user = Emulator.getGameEnvironment().getUserManager().getUser(json.user_id);
        if (user != null) {
            UserStats stats = user.getUserStats();
            String periodBefore = EarningsNotifications.period(user, EarningsCategory.ACHIEVEMENTS);
            stats.addAchievementScore(room(stats.getAchievementScore(), json.amount));
            // Saved now: a score held only in memory is lost if the hotel stops before the user logs out.
            stats.run();
            if (user.getClient() != null) {
                user.getClient().sendResponse(new UserAchievementScoreComposer(user));
            }
            EarningsNotifications.afterProgress(user, EarningsCategory.ACHIEVEMENTS, periodBefore);
            this.message = "";
            return;
        }

        UserInfo info = UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        // A user who logs in meanwhile keeps the higher score: their stats are saved with GREATEST(achievement_score).
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_settings SET achievement_score = LEAST(achievement_score + ?, 2147483647) WHERE user_id = ? LIMIT 1")) {
            statement.setInt(1, json.amount);
            statement.setInt(2, info.getId());
            if (statement.executeUpdate() == 0) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "user not found";
                return;
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give achievement score over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give achievement score";
            return;
        }

        this.message = "offline";
    }

    /** Why the payload is refused, or null when the score may be given. */
    static String check(GiveAchievementScoreJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    /** How much of {@code amount} fits on a score of {@code current} before the largest int. */
    static int room(int current, int amount) {
        return (int) Math.min(amount, Math.max(0L, (long) Integer.MAX_VALUE - current));
    }

    static class GiveAchievementScoreJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The score to add, 1 – rcon.giveachievementscore.max_amount (default 10,000). */
        public int amount = 0;
    }
}
