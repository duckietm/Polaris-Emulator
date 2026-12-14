package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.interactions.wired.effects.WiredEffectGiveReward;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.hotel.wired.WiredHandler;

/**
 * Gives a user the prize of a wired reward box, as if the box fired for them (a CMS game reward). The box's own rules
 * hold: its limit, how often one user may win, unique prizes and the chance of each prize; the user gets the box's
 * own pop-up. The user must be online; the box's room is loaded when it is not.
 */
public class GiveWiredReward extends RCONMessage<GiveWiredReward.GiveWiredRewardJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveWiredReward.class);

    public GiveWiredReward() {
        super(GiveWiredRewardJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveWiredRewardJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        User user = environment.getUserManager().getUser(json.user_id);
        if (user == null || user.getClient() == null) {
            boolean exists = user != null || UserManager.getOfflineUserInfo(json.user_id) != null;
            this.status = exists ? RCONMessage.STATUS_ERROR : RCONMessage.USER_NOT_FOUND;
            this.message = exists ? "user is offline" : "user not found";
            return;
        }

        int roomId;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            roomId = roomOfItem(connection, json.wired_item_id);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not find a wired reward box over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give wired reward";
            return;
        }

        Room room = roomId > 0 ? environment.getRoomManager().loadRoom(roomId, true) : null;
        UserItem item = room != null ? room.getUserItem(json.wired_item_id) : null;
        if (!(item instanceof WiredEffectGiveReward box)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "wired reward box not found";
            return;
        }

        if (box.getRewardItems().isEmpty()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "wired reward box has no prizes";
            return;
        }

        if (!WiredHandler.getReward(user, box)) {
            // The box told the user why (limit, already won, unlucky); the CMS only learns that nothing was given.
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "no reward given";
            return;
        }

        this.message = "";
    }

    /** Why the payload is refused, or null when the box may be tried. */
    static String check(GiveWiredRewardJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        return json.wired_item_id > 0 ? null : "invalid wired item";
    }

    /** The room a placed item stands in, or 0 when it is in an inventory or does not exist. */
    private static int roomOfItem(Connection connection, int itemId) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT room_id FROM items WHERE id = ? LIMIT 1")) {
            statement.setInt(1, itemId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    static class GiveWiredRewardJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The item id of the placed wired reward box (wf_act_give_reward). */
        @Positive(message = "invalid wired item")
        public int wired_item_id = -1;
    }
}
