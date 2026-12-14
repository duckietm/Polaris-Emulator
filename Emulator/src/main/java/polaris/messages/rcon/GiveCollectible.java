package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.collectibles.CollectibleData.Owned;
import polaris.hotel.collectibles.CollectibleData.Product;
import polaris.hotel.collectibles.CollectiblesRuntime;
import polaris.hotel.collectibles.CollectiblesService;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.collectibles.CollectibleGrants;

/**
 * Mints the next serial of a collectible product ({@code collectible_products.product_code}) to a user, online or
 * offline (a CMS reward), exactly as :givecollectible does: one token per call through
 * {@link CollectiblesService#mint}, so the serial, the mint limit and the collector score stay right. An online user
 * gets what a purchase gives (the furni, badge or effect, the collectibles inventory update, the score); an offline
 * one gets the token, and its furni, badge or effect is written to the database for the next login. Needs
 * {@code hotel.collectibles.enabled}; unknown and sold-out products are refused.
 */
public class GiveCollectible extends RCONMessage<GiveCollectible.GiveCollectibleJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveCollectible.class);

    /** What {@code users_collectibles.source} records for a token given over RCON. */
    static final String SOURCE = "rcon";

    /** The answer when an offline user got the token but writing its furni, badge or effect failed. */
    static final String OFFLINE_ITEM_FAILED = "offline, item failed";

    public GiveCollectible() {
        super(GiveCollectibleJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveCollectibleJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        CollectiblesRuntime runtime = CollectiblesRuntime.installed();
        if (runtime == null || !CollectiblesRuntime.currentSettings().enabled()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "collectibles are disabled";
            return;
        }

        String productCode = json.product_code.strip();
        CollectiblesService service = runtime.service();

        User user = runtime.onlineUser().apply(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Optional<Owned> minted;
        try {
            String refusal = refusal(service.product(productCode));
            if (refusal != null) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = refusal;
                return;
            }

            minted = service.mint(info.getId(), productCode, SOURCE, CollectiblesRuntime.now());
        } catch (Exception e) {
            LOGGER.error("Could not give a collectible over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give collectible";
            return;
        }

        if (minted.isEmpty()) {
            // The last serial went between the look-up and the mint.
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "collectible sold out";
            return;
        }

        // Looked up again: the user may have logged in while the token was written.
        User online = runtime.onlineUser().apply(info.getId());
        if (online == null || online.getClient() == null) {
            // Its furni, badge or effect goes to the database, as a purchase would have handed it out.
            try {
                List<UserItem> furni = CollectibleOfflineDelivery.deliver(
                        info.getId(),
                        CollectibleGrants.offlineDeliveries(info.getId(), List.of(minted.get())),
                        Emulator.getDatabase().getDataSource());
                RconFurniDelivery.deliver(Emulator.getGameEnvironment(), info.getId(), furni);
            } catch (Exception e) {
                // The token is given; only its item is missing. Not an error answer: a CMS that retried would
                // mint a second serial.
                LOGGER.error("Could not deliver the item of an RCON collectible to user {}", info.getId(), e);
                this.message = OFFLINE_ITEM_FAILED;
                return;
            }
            this.message = "offline";
            return;
        }

        try {
            CollectibleGrants.announce(online, List.of(minted.get()));
        } catch (Exception e) {
            // The token is given; the client sees it on the next hub refresh.
            LOGGER.warn("Could not announce an RCON collectible to user {}", info.getId(), e);
        }
        this.message = "";
    }

    /** Why the product cannot be given, or null when its next serial may be minted. */
    static String refusal(Optional<Product> product) {
        if (product.isEmpty()) {
            return "unknown collectible";
        }

        return product.get().canMintMore() ? null : "collectible sold out";
    }

    /** Why the payload is refused, or null when it may be given (the product is looked up later). */
    static String check(GiveCollectibleJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        String code = json.product_code == null ? null : json.product_code.strip();
        return CollectiblesService.isValidCode(code) ? null : "invalid product";
    }

    static class GiveCollectibleJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The product to mint ({@code collectible_products.product_code}). */
        @Size(max = CollectiblesService.MAX_CODE_LENGTH + 16, message = "invalid product")
        public String product_code = "";
    }
}
