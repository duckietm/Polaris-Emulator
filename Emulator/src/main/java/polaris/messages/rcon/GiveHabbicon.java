package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.habbicons.HabbiconService;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

/**
 * Gives a user a habbicon, online or offline (a CMS reward), through the grant the reward track uses for a habbicon
 * prize: it becomes owned and new, at no cost, and a collection it completes offers its reward to claim. An unknown
 * habbicon or one the user already has is refused.
 */
public class GiveHabbicon extends RCONMessage<GiveHabbicon.GiveHabbiconJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveHabbicon.class);

    public GiveHabbicon() {
        super(GiveHabbiconJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveHabbiconJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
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

        HabbiconService service = user != null && user.getHabbiconService() != null
                ? user.getHabbiconService()
                : new HabbiconService(Emulator.getDatabase().getDataSource());
        HabbiconService.Change change;
        try {
            change = service.grantPrize(info.getId(), json.habbicon_id);
        } catch (HabbiconService.Rejected rejected) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = refusal(rejected.code());
            return;
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a habbicon over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give habbicon";
            return;
        }

        // Looked up again: the user may have logged in while the habbicon was written.
        User online = userManager.getUser(info.getId());
        if (online == null) {
            this.message = "offline";
            return;
        }
        if (online.getClient() != null) {
            HabbiconService.publish(online, change);
        }
        this.message = "";
    }

    /** The answer for a grant the habbicon service refused (code 4 already owned, otherwise unknown). */
    static String refusal(int code) {
        return code == 4 ? "habbicon already owned" : "habbicon not found";
    }

    /** Why the payload is refused, or null when it may be given (the habbicon is looked up later). */
    static String check(GiveHabbiconJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return json.habbicon_id > 0 ? null : "invalid habbicon";
    }

    static class GiveHabbiconJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The habbicon to give (habbicons.id). */
        @Positive(message = "invalid habbicon")
        public int habbicon_id = -1;
    }
}
