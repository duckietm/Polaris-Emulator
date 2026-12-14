package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.users.ChatStyleRepository;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.users.ChatStyleNotificationComposer;

/**
 * Unlocks a purchasable chat bubble style for a user, online or offline (a CMS reward), exactly as buying the
 * catalog offer that sells it does: a row in {@code users_chat_styles}, and an online client is told with the same
 * notification so the style shows in its selector at once. Only a style some catalog offer sells
 * ({@code chat_bubbles.catalog_item_id}) can be owned; every other style is free, HC-only or permission-gated and
 * is refused here.
 */
public class GiveChatStyle extends RCONMessage<GiveChatStyle.GiveChatStyleJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveChatStyle.class);

    public GiveChatStyle() {
        super(GiveChatStyleJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveChatStyleJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        if (!ChatStyleRepository.isPurchasable(json.style_id)) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "unknown chat style";
            return;
        }

        UserManager userManager = Emulator.getGameEnvironment().getUserManager();
        User user = userManager.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        boolean added;
        try {
            added = ChatStyleRepository.grantOwnership(info.getId(), json.style_id);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a chat style over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give chat style";
            return;
        }

        if (!added) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "chat style already owned";
            return;
        }

        // Looked up again: a user who logged in during the write has already read their styles without this one.
        User online = userManager.getUser(info.getId());
        if (online != null && online.getClient() != null) {
            online.getClient().sendResponse(new ChatStyleNotificationComposer(true, json.style_id));
            this.message = "";
            return;
        }

        this.message = "offline";
    }

    /** Why the payload is refused, or null when the style may be looked up. */
    static String check(GiveChatStyleJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return json.style_id > 0 ? null : "invalid chat style";
    }

    static class GiveChatStyleJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The chat bubble style id (chat_bubbles.type) a catalog offer sells. */
        @Positive(message = "invalid chat style")
        public int style_id = -1;
    }
}
