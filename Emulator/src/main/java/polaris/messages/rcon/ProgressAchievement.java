package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;

/**
 * Adds achievement progress, online or offline. An online user gets it at once; for an offline user it is queued
 * and applied, with its badges and rewards, at the next login.
 */
public class ProgressAchievement extends RCONMessage<ProgressAchievement.ProgressAchievementJSON> {
    static final int DEFAULT_MAX_PROGRESS = 10_000;
    static final String OFFLINE = "offline";
    static final String FAILED = "failed to progress achievement";

    public ProgressAchievement() {
        super(ProgressAchievementJSON.class);
    }

    @Override
    public void handle(Gson gson, ProgressAchievementJSON json) {
        int maxProgress = parseMaxProgress(
                Emulator.getConfig().getValue("rcon.achievement.max_progress", String.valueOf(DEFAULT_MAX_PROGRESS)));
        if (json.progress > maxProgress) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "progress must be between 1 and " + maxProgress;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        Achievement achievement = environment.getAchievementManager().getAchievement(json.achievement_id);

        if (user != null) {
            if (achievement != null) {
                AchievementManager.progressAchievement(user, achievement, json.progress);
            } else {
                this.status = RCONMessage.STATUS_ERROR;
            }
            return;
        }

        // An offline user: the progress is queued and applied, with its badges and rewards, at the next login.
        if (UserManager.getOfflineUserInfo(json.user_id) == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            return;
        }

        if (achievement == null) {
            this.status = RCONMessage.STATUS_ERROR;
            return;
        }

        if (!AchievementManager.queueProgressForNextLogin(json.user_id, achievement, json.progress)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = FAILED;
            return;
        }

        this.message = OFFLINE;
    }

    static int parseMaxProgress(String configured) {
        try {
            int parsed = Integer.parseInt(configured);
            if (parsed > 0) {
                return parsed;
            }
        } catch (NumberFormatException _) {
        }

        return DEFAULT_MAX_PROGRESS;
    }

    static class ProgressAchievementJSON {

        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid achievement")
        public int achievement_id;

        @Positive(message = "invalid progress")
        public int progress;
    }
}
