package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogPage;
import polaris.hotel.catalog.layouts.RoomBundleLayout;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

public class SendRoomBundle extends RCONMessage<SendRoomBundle.JSON> {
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

        // An online user is held to their room limit (and told so); the copy is written in one transaction.
        if (!bundle.tryBuyRoom(user, info.getId(), info.getUsername())) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message =
                    user != null ? "room bundle could not be given (room limit?)" : "room bundle could not be given";
            return;
        }

        this.message = user != null ? "" : "offline";
    }

    static class JSON {
        @Positive(message = "invalid user")
        public int user_id;

        @Positive(message = "invalid catalog page")
        public int catalog_page;
    }
}
