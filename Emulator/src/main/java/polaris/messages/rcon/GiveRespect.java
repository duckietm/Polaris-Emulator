package polaris.messages.rcon;

import com.google.gson.Gson;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.users.UserDataComposer;

public class GiveRespect extends RCONMessage<GiveRespect.JSONGiveRespect> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveRespect.class);

    public GiveRespect() {
        super(JSONGiveRespect.class);
    }

    @Override
    public void handle(Gson gson, JSONGiveRespect object) {
        int maxAmount = RconGrantGuard.parseMaxAmount(Emulator.getConfig()
                .getValue("rcon.grant.max_amount", String.valueOf(RconGrantGuard.DEFAULT_MAX_AMOUNT)));
        String validationError = RconGrantGuard.validateUserId(object.user_id);
        if (validationError == null) {
            validationError =
                    RconGrantGuard.validateNonNegativeAmount(object.respect_given, maxAmount, "respect_given");
        }
        if (validationError == null) {
            validationError =
                    RconGrantGuard.validateNonNegativeAmount(object.respect_received, maxAmount, "respect_received");
        }
        if (validationError == null) {
            validationError =
                    RconGrantGuard.validateNonNegativeAmount(object.daily_respects, maxAmount, "daily_respects");
        }
        if (validationError == null
                && object.respect_given == 0
                && object.respect_received == 0
                && object.daily_respects == 0) {
            validationError = "no respect grant provided";
        }
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        User user = Emulator.getGameEnvironment().getUserManager().getUser(object.user_id);

        if (user != null) {
            UserStats stats = user.getUserStats();
            stats.respectPointsReceived = add(stats.respectPointsReceived, object.respect_received);
            stats.respectPointsGiven = add(stats.respectPointsGiven, object.respect_given);
            stats.respectPointsToGive = add(stats.respectPointsToGive, object.daily_respects);
            // Saved now, as a purchase saves the stats: a grant held only in memory is lost if the hotel stops
            // before the user logs out.
            stats.run();
            if (user.getClient() != null) {
                user.getClient().sendResponse(new UserDataComposer(user));
            }
        } else {
            if (!RconUserLookup.userExists(object.user_id)) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "user not found";
                return;
            }

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "UPDATE users_settings SET respects_given = LEAST(respects_given + ?, 2147483647), respects_received = LEAST(respects_received + ?, 2147483647), daily_respect_points = LEAST(daily_respect_points + ?, 2147483647) WHERE user_id = ? LIMIT 1")) {
                statement.setInt(1, object.respect_given);
                statement.setInt(2, object.respect_received);
                statement.setInt(3, object.daily_respects);
                statement.setInt(4, object.user_id);
                if (statement.executeUpdate() == 0) {
                    this.status = RCONMessage.USER_NOT_FOUND;
                    this.message = "user not found";
                    return;
                }
            } catch (SQLException e) {
                this.status = RCONMessage.SYSTEM_ERROR;
                this.message = "failed to give respect";
                LOGGER.error("Caught SQL exception", e);
                return;
            }

            this.message = "offline";
        }
    }

    /** A counter plus a grant, held at the largest int instead of turning negative. */
    static int add(int current, int amount) {
        long sum = (long) current + amount;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(0, sum));
    }

    static class JSONGiveRespect {
        public int user_id;
        public int respect_given = 0;
        public int respect_received = 0;
        public int daily_respects = 0;
    }
}
