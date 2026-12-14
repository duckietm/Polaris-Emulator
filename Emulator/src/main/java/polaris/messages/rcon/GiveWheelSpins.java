package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.wheel.WheelManager;
import polaris.messages.outgoing.wheel.WheelDataComposer;

/**
 * Gives a user extra fortune wheel spins, online or offline (a CMS game reward), the spins a "spin" prize or a
 * purchase adds. They keep until used, unlike the daily free spins, and stop at the wheel's own cap
 * ({@link WheelManager#MAX_EXTRA_SPINS}). Refused while the wheel is turned off. An online user's wheel shows the new
 * balance at once.
 */
public class GiveWheelSpins extends RCONMessage<GiveWheelSpins.GiveWheelSpinsJSON> {

    /** The most one call may add, unless {@code rcon.givewheelspins.max_amount} says otherwise. */
    static final int DEFAULT_MAX_AMOUNT = 1_000;

    public GiveWheelSpins() {
        super(GiveWheelSpinsJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveWheelSpinsJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(
                Emulator.getConfig().getValue("rcon.givewheelspins.max_amount", String.valueOf(DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        WheelManager wheel = environment.getWheelManager();
        if (wheel == null || !wheel.isEnabled()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "wheel is disabled";
            return;
        }

        UserManager users = environment.getUserManager();
        User user = users.getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        if (!wheel.giveExtraSpins(info.getId(), json.amount)) {
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give wheel spins";
            return;
        }

        // Looked up again: a user who logged in meanwhile reads the new balance from the database.
        User online = users.getUser(info.getId());
        if (online != null && online.getClient() != null) {
            online.getClient()
                    .sendResponse(new WheelDataComposer(
                            wheel.getUserState(info.getId()),
                            wheel.getSpinCost(),
                            wheel.getSpinCostType(),
                            wheel.getPrizes()));
        }
        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when the spins may be given. */
    static String check(GiveWheelSpinsJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    static class GiveWheelSpinsJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The extra spins to add, 1 – rcon.givewheelspins.max_amount (default 1,000). */
        public int amount = 0;
    }
}
