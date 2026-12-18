package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.messages.outgoing.users.UserDataComposer;

public class ChangeUsername extends RCONMessage<ChangeUsername.JSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChangeUsername.class);

    public ChangeUsername() {
        super(ChangeUsername.JSON.class);
    }

    /**
     * allow_name_change is ENUM('0','1'): a boolean or number is taken as the enum's index, so true stored '0' and
     * took the name change away from the offline user it was meant to grant it to. Its text value is written instead.
     */
    static void bindAllowNameChange(PreparedStatement statement, boolean canChange) throws SQLException {
        statement.setString(1, canChange ? "1" : "0");
    }

    @Override
    public void handle(Gson gson, JSON json) {
        try {
            if (json.user_id <= 0) {
                this.status = RCONMessage.USER_NOT_FOUND;
                this.message = "User not found";
                return;
            }

            boolean success = true;

            User user = Emulator.getGameServer().getGameClientManager().getUser(json.user_id);
            if (user != null) {
                if (json.canChange) user.alert(Emulator.getTexts().getValue("rcon.alert.user.change_username"));

                user.getUserStats().allowNameChange = json.canChange;
                user.getClient().sendResponse(new UserDataComposer(user));
            } else {
                try (Connection connection =
                        Emulator.getDatabase().getDataSource().getConnection()) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE users_settings SET allow_name_change = ? WHERE user_id = ? LIMIT 1")) {
                        bindAllowNameChange(statement, json.canChange);
                        statement.setInt(2, json.user_id);

                        success = statement.executeUpdate() >= 1;
                    }
                } catch (SQLException sqlException) {
                    // Nothing was written: never answer "Sent successfully." for it.
                    LOGGER.error("Caught SQL exception", sqlException);
                    success = false;
                }
            }

            this.status = success ? RCONMessage.STATUS_OK : RCONMessage.STATUS_ERROR;
            this.message = success ? "Sent successfully." : "There was an error updating this user.";
        } catch (Exception e) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "Exception occurred";
            LOGGER.error("Exception occurred", e);
        }
    }

    static class JSON {
        @Positive(message = "invalid user")
        public int user_id;

        public boolean canChange;
    }
}
