package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.catalog.layouts.RoomBundleLayout;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

public class SendRoomBundle extends RCONMessage<SendRoomBundle.JSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(SendRoomBundle.class);

    public SendRoomBundle() {
        super(JSON.class);
    }

    @Override
    public void handle(Gson gson, JSON json) {
        if (json.catalog_page <= 0 || json.user_id <= 0) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = json.user_id <= 0 ? "invalid user" : "invalid catalog page";
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        CatalogPage page = environment.getCatalogManager().getCatalogPage(json.catalog_page);
        if (!(page instanceof RoomBundleLayout bundle)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "not a room bundle page";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        // An online user is held to their room limit (and told so), an offline one to the rooms stored for them; the
        // copy is written in one transaction.
        RoomBundleLayout.RoomBundleGrant grant;
        try {
            grant = user == null && RconRoomLimit.offlineLimitReached(info)
                    ? RoomBundleLayout.RoomBundleGrant.ROOM_LIMIT
                    : bundle.giveRoom(user, info.getId(), info.getUsername());
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not read the room limit of user {} over RCON", info.getId(), e);
            grant = RoomBundleLayout.RoomBundleGrant.FAILED;
        }
        this.status = statusFor(grant);
        this.message = messageFor(grant, user != null);
    }

    /** The RCON status for what came of the copy: a database error is a system error, not a refusal. */
    static int statusFor(RoomBundleLayout.RoomBundleGrant grant) {
        return switch (grant) {
            case GIVEN -> RCONMessage.STATUS_OK;
            case ROOM_LIMIT, NO_ROOM -> RCONMessage.STATUS_ERROR;
            case FAILED -> RCONMessage.SYSTEM_ERROR;
        };
    }

    /** The answer text; the given and refused texts are the ones the CMS already knows. */
    static String messageFor(RoomBundleLayout.RoomBundleGrant grant, boolean online) {
        return switch (grant) {
            case GIVEN -> online ? "" : "offline";
            case ROOM_LIMIT -> "room bundle could not be given (room limit?)";
            case NO_ROOM -> "room bundle could not be given";
            case FAILED -> "failed to give room bundle";
        };
    }

    static class JSON {
        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid catalog page")
        public int catalog_page;
    }
}
