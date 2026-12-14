package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.users.RoomUserDataComposer;
import polaris.messages.outgoing.users.MeMenuSettingsComposer;
import polaris.messages.outgoing.users.UpdateUserLookComposer;

public class UpdateUser extends RCONMessage<UpdateUser.JSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(UpdateUser.class);
    static final int DEFAULT_MAX_ACHIEVEMENT_SCORE_DELTA = 10_000;
    static final int MAX_LOOK_LENGTH = 256;
    private static final Pattern LOOK_PATTERN = Pattern.compile("^[A-Za-z0-9.-]{1,256}$");

    public UpdateUser() {
        super(UpdateUser.JSON.class);
    }

    @Override
    public void handle(Gson gson, JSON json) {
        if (json.user_id > 0) {
            int maxAchievementScoreDelta = parseMaxAchievementScoreDelta(Emulator.getConfig()
                    .getValue(
                            "rcon.updateuser.max_achievement_score_delta",
                            String.valueOf(DEFAULT_MAX_ACHIEVEMENT_SCORE_DELTA)));
            if (!isValidAchievementScoreDelta(json.achievement_score, maxAchievementScoreDelta)) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "invalid achievement score";
                return;
            }

            if (!isValidLook(json.look)) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "invalid look";
                return;
            }

            User user = Emulator.getGameEnvironment().getUserManager().getUser(json.user_id);

            if (user != null) {
                user.getUserStats().addAchievementScore(json.achievement_score);

                if (json.block_following != -1) {
                    user.getUserStats().blockFollowing = json.block_following == 1;
                }

                if (json.block_friendrequests != -1) {
                    user.getUserStats().blockFriendRequests = json.block_friendrequests == 1;
                }

                if (json.block_roominvites != -1) {
                    user.getUserStats().blockRoomInvites = json.block_roominvites == 1;
                }

                if (json.old_chat != -1) {
                    user.getUserStats().preferOldChat = json.old_chat == 1;
                }

                if (json.block_camera_follow != -1) {
                    user.getUserStats().blockCameraFollow = json.block_camera_follow == 1;
                }

                if (!json.look.isEmpty()) {
                    user.getUserInfo().setLook(json.look);
                    if (user.getClient() != null) {
                        user.getClient().sendResponse(new UpdateUserLookComposer(user).compose());
                    }

                    if (user.getUserInfo().getCurrentRoom() != null) {
                        user.getUserInfo().getCurrentRoom().sendComposer(new RoomUserDataComposer(user).compose());
                    }
                }

                user.getUserStats().run();
                // The changes are saved: an online user without a connection (logging out) is just not told, where
                // before the update threw here and the CMS was answered with a failure.
                if (user.getClient() != null) {
                    user.getClient().sendResponse(new MeMenuSettingsComposer(user));
                }
            } else {
                try (Connection connection =
                        Emulator.getDatabase().getDataSource().getConnection()) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE users_settings SET achievement_score = achievement_score + ? "
                                    + (json.block_following != -1 ? ", block_following = ?" : "")
                                    + (json.block_friendrequests != -1 ? ", block_friendrequests = ?" : "")
                                    + (json.block_roominvites != -1 ? ", block_roominvites = ?" : "")
                                    + (json.old_chat != -1 ? ", old_chat = ?" : "")
                                    + (json.block_camera_follow != -1 ? ", block_camera_follow = ?" : "")
                                    + " WHERE user_id = ? LIMIT 1")) {
                        int index = 1;
                        statement.setInt(index, json.achievement_score);
                        index++;

                        if (json.block_following != -1) {
                            statement.setString(index, json.block_following == 1 ? "1" : "0");
                            index++;
                        }
                        if (json.block_friendrequests != -1) {
                            statement.setString(index, json.block_friendrequests == 1 ? "1" : "0");
                            index++;
                        }
                        if (json.block_roominvites != -1) {
                            statement.setString(index, json.block_roominvites == 1 ? "1" : "0");
                            index++;
                        }
                        if (json.old_chat != -1) {
                            statement.setString(index, json.old_chat == 1 ? "1" : "0");
                            index++;
                        }
                        if (json.block_camera_follow != -1) {
                            statement.setString(index, json.block_camera_follow == 1 ? "1" : "0");
                            index++;
                        }
                        statement.setInt(index, json.user_id);
                        if (statement.executeUpdate() == 0) {
                            this.status = RCONMessage.USER_NOT_FOUND;
                            this.message = "user not found";
                            return;
                        }
                    }

                    if (!json.look.isEmpty()) {
                        try (PreparedStatement statement =
                                connection.prepareStatement("UPDATE users SET look = ? WHERE id = ? LIMIT 1")) {
                            statement.setString(1, json.look);
                            statement.setInt(2, json.user_id);
                            if (statement.executeUpdate() == 0) {
                                this.status = RCONMessage.USER_NOT_FOUND;
                                this.message = "user not found";
                                return;
                            }
                        }
                    }
                } catch (SQLException e) {
                    LOGGER.error("Caught SQL exception", e);
                    this.status = RCONMessage.SYSTEM_ERROR;
                    this.message = "failed to update user";
                }
            }
        } else {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "invalid user";
        }
    }

    static boolean isValidAchievementScoreDelta(int achievementScoreDelta, int maxAchievementScoreDelta) {
        return achievementScoreDelta >= 0 && achievementScoreDelta <= maxAchievementScoreDelta;
    }

    static int parseMaxAchievementScoreDelta(String configured) {
        try {
            int parsed = Integer.parseInt(configured);
            if (parsed >= 0) {
                return parsed;
            }
        } catch (NumberFormatException _) {
        }

        return DEFAULT_MAX_ACHIEVEMENT_SCORE_DELTA;
    }

    static boolean isValidLook(String look) {
        return look == null
                || look.isEmpty()
                || (look.length() <= MAX_LOOK_LENGTH
                        && LOOK_PATTERN.matcher(look).matches());
    }

    static class JSON {

        @Positive(message = "invalid user")
        public int user_id;

        @PositiveOrZero(message = "invalid achievement score")
        public int achievement_score = 0;

        @Min(value = -1, message = "invalid block_following")
        @Max(value = 1, message = "invalid block_following")
        public int block_following = -1;

        @Min(value = -1, message = "invalid block_friendrequests")
        @Max(value = 1, message = "invalid block_friendrequests")
        public int block_friendrequests = -1;

        @Min(value = -1, message = "invalid block_roominvites")
        @Max(value = 1, message = "invalid block_roominvites")
        public int block_roominvites = -1;

        @Min(value = -1, message = "invalid old_chat")
        @Max(value = 1, message = "invalid old_chat")
        public int old_chat = -1;

        @Min(value = -1, message = "invalid block_camera_follow")
        @Max(value = 1, message = "invalid block_camera_follow")
        public int block_camera_follow = -1;

        @Size(max = MAX_LOOK_LENGTH, message = "invalid look")
        @jakarta.validation.constraints.Pattern(regexp = "^$|[A-Za-z0-9.-]+", message = "invalid look")
        public String look = "";

        public boolean strip_unredeemed_clothing = false;
        // More could be added in the future.
    }
}
