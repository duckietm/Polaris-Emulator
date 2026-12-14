package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;

/** Makes one user ignore another, online or offline; an offline user has the ignore at the next login. */
public class IgnoreUser extends RCONMessage<IgnoreUser.JSONIgnoreUser> {
    private static final Logger LOGGER = LoggerFactory.getLogger(IgnoreUser.class);
    static final String CANNOT_IGNORE = "user cannot be ignored";
    static final String FAILED = "failed to ignore user";

    public IgnoreUser() {
        super(JSONIgnoreUser.class);
    }

    @Override
    public void handle(Gson gson, JSONIgnoreUser object) {
        if (object.user_id == object.target_id) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "cannot ignore self";
            return;
        }

        if (!RconUserLookup.userExists(object.user_id) || !RconUserLookup.userExists(object.target_id)) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        UserManager users = Emulator.getGameEnvironment().getUserManager();
        // As in the hotel: staff that may not be ignored stay unignorable. Checked here, online and offline, because
        // UserStats.ignoreUser whispers its refusal to a client an RCON call does not have.
        User target = users.getUser(object.target_id);
        if (target != null
                && !Emulator.getConfig().getBoolean("hotel.allow.ignore.staffs")
                && target.hasPermission(Permission.ACC_UNIGNORABLE)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = CANNOT_IGNORE;
            return;
        }

        User user = users.getUser(object.user_id);

        if (user != null) {
            user.getUserStats().ignoreUser(user.getClient(), object.target_id);
        } else {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT IGNORE INTO users_ignored (user_id, target_id) VALUES (?, ?)")) {
                statement.setInt(1, object.user_id);
                statement.setInt(2, object.target_id);
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Could not store an RCON ignore for user {}", object.user_id, e);
                this.status = RCONMessage.SYSTEM_ERROR;
                this.message = FAILED;
                return;
            }

            this.message = "offline";
        }
    }

    static class JSONIgnoreUser {

        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid target")
        public int target_id;
    }
}
