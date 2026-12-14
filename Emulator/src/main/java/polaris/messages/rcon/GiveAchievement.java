package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementLevel;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;

/**
 * Brings a user's achievement up to a level, online or offline (a CMS game reward): the next level by default. The
 * missing progress goes through the hotel's own achievement progress, so badges, score and level rewards come as if
 * the user earned them; an offline user gets them at the next login.
 */
public class GiveAchievement extends RCONMessage<GiveAchievement.GiveAchievementJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveAchievement.class);

    public GiveAchievement() {
        super(GiveAchievementJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveAchievementJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        AchievementManager manager = environment.getAchievementManager();
        Achievement achievement = json.achievement_id > 0
                ? manager.getAchievement(json.achievement_id)
                : manager.getAchievement(json.achievement.strip());
        if (achievement == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "achievement not found";
            return;
        }

        if (!isEnabled(achievement)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "achievement is disabled";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        if (user == null && UserManager.getOfflineUserInfo(json.user_id) == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        int current;
        if (user != null) {
            current = Math.max(0, user.getUserStats().getAchievementProgress(achievement));
        } else {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
                current = storedProgress(connection, json.user_id, achievement);
            } catch (SQLException | RuntimeException e) {
                LOGGER.error("Could not read achievement progress over RCON", e);
                this.status = RCONMessage.SYSTEM_ERROR;
                this.message = "failed to give achievement";
                return;
            }
        }

        Map<Integer, AchievementLevel> levels = achievement.levels();
        AchievementLevel target = targetLevel(levels, current, json.level);
        if (target == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = json.level > 0 ? "level not found" : "achievement already completed";
            return;
        }

        int missing = target.progress - current;
        if (missing <= 0) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "level already reached";
            return;
        }

        if (user != null) {
            AchievementManager.progressAchievement(user, achievement, missing);
            this.message = "";
            return;
        }

        if (!AchievementManager.queueProgressForNextLogin(json.user_id, achievement, missing)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give achievement";
            return;
        }

        // A user who logged in while the progress was stored gets it now, not at the next login.
        User online = environment.getUserManager().getUser(json.user_id);
        if (online != null) {
            AchievementManager.processQueuedAchievements(online);
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given (the achievement is looked up later). */
    static String check(GiveAchievementJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.achievement_id < 0
                || (json.achievement_id == 0 && (json.achievement == null || json.achievement.isBlank()))) {
            return "invalid achievement";
        }

        if (json.level < 0) {
            return "invalid level";
        }

        return null;
    }

    /** States 0, 2 and 3 never progress (see AchievementManager). */
    static boolean isEnabled(Achievement achievement) {
        return achievement.state != 0 && achievement.state != 2 && achievement.state != 3;
    }

    /**
     * The level to bring the user to: the one asked for, or else the level after the one the progress reached. Null
     * when that level does not exist.
     */
    static AchievementLevel targetLevel(Map<Integer, AchievementLevel> levels, int progress, int requested) {
        if (requested > 0) {
            return levels.get(requested);
        }

        int reached = 0;
        for (AchievementLevel level : levels.values()) {
            if (progress >= level.progress && level.level > reached) {
                reached = level.level;
            }
        }

        return levels.get(reached + 1);
    }

    /** Saved progress plus progress already waiting for the next login. */
    private static int storedProgress(Connection connection, int userId, Achievement achievement) throws SQLException {
        long progress = 0;
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT progress FROM users_achievements WHERE user_id = ? AND achievement_name = ? LIMIT 1")) {
            statement.setInt(1, userId);
            statement.setString(2, achievement.name);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) progress += Math.max(0, set.getInt(1));
            }
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT amount FROM users_achievements_queue WHERE user_id = ? AND achievement_id = ? LIMIT 1")) {
            statement.setInt(1, userId);
            statement.setInt(2, achievement.id);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) progress += Math.max(0, set.getLong(1));
            }
        }

        return (int) Math.min(Integer.MAX_VALUE, progress);
    }

    static class GiveAchievementJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The achievement's id; or leave it 0 and give its name. */
        public int achievement_id = 0;

        /** The achievement's name, e.g. "RoomEntry" (used when achievement_id is 0). */
        @Size(max = 64, message = "invalid achievement")
        public String achievement;

        /** The level to reach; 0 (default) = the next level. */
        public int level = 0;
    }
}
