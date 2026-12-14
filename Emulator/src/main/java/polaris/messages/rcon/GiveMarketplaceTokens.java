package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.catalog.marketplace.MarketplaceTokenService;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;

/**
 * Adds marketplace selling tokens to a user, online or offline (a CMS game reward), through the same service the
 * buy-tokens window uses, without charging credits. Also given while the hotel has tokens off
 * ({@code marketplace.tokens.enabled}): offers are free then, and the tokens wait until they are switched on. The
 * balance stops at the largest int. The client
 * is not sent anything: the hotel only tells it the token count in answer to its can-make-offer request, which reads
 * the balance from the database each time.
 */
public class GiveMarketplaceTokens extends RCONMessage<GiveMarketplaceTokens.GiveMarketplaceTokensJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveMarketplaceTokens.class);

    /** The most one call may add, unless {@code rcon.givemarketplacetokens.max_amount} says otherwise. */
    static final int DEFAULT_MAX_AMOUNT = 1_000;

    public GiveMarketplaceTokens() {
        super(GiveMarketplaceTokensJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveMarketplaceTokensJSON json) {
        ConfigurationManager config = Emulator.getConfig();
        int maxAmount = RconGrantGuard.parseMaxAmount(
                config.getValue("rcon.givemarketplacetokens.max_amount", String.valueOf(DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        MarketplaceTokenService tokens = MarketplaceTokenService.installed();
        if (tokens == null) {
            tokens = new MarketplaceTokenService(Emulator.getDatabase().getDataSource(), config);
        }

        User user = Emulator.getGameEnvironment().getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        try {
            tokens.give(info.getId(), json.amount);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give marketplace tokens over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give marketplace tokens";
            return;
        }

        this.message = user != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when the tokens may be given. */
    static String check(GiveMarketplaceTokensJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }
        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    static class GiveMarketplaceTokensJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The tokens to add, 1 – rcon.givemarketplacetokens.max_amount (default 1,000). */
        public int amount = 0;
    }
}
