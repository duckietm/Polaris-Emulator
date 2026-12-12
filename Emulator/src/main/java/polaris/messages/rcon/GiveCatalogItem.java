package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionGuildFurni;
import polaris.hotel.items.interactions.InteractionGuildGate;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;

/**
 * Gives a catalogue offer for free, online or offline (a CMS game reward): every furni the offer holds, as many as
 * buying it {@code amount} times would, put straight into the inventory in one transaction (all or none). An offer
 * that holds anything but plain floor and wall furni (a pet, bot, effect, badge, club or group furni) or is a
 * limited edition is refused: give those with givepet, giveeffect, givebadge or modifysubscription.
 */
public class GiveCatalogItem extends RCONMessage<GiveCatalogItem.GiveCatalogItemJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveCatalogItem.class);

    public GiveCatalogItem() {
        super(GiveCatalogItemJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveCatalogItemJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(Emulator.getConfig()
                .getValue("rcon.givefurni.max_amount", String.valueOf(GiveFurni.DEFAULT_MAX_AMOUNT)));
        String validationError = check(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        CatalogItem offer = environment.getCatalogManager().getCatalogItem(json.catalog_item_id);
        if (offer == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "catalog item not found";
            return;
        }

        if (offer.isLimited()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "limited catalog items cannot be given";
            return;
        }

        List<Item> copies = new ArrayList<>();
        for (Item baseItem : offer.getBaseItems()) {
            String contentError = checkContent(baseItem);
            if (contentError != null) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = contentError;
                return;
            }

            int count = offer.getItemAmount(baseItem.getId()) * json.amount;
            for (int i = 0; i < count; i++) {
                copies.add(baseItem);
            }
        }

        if (copies.isEmpty()) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "catalog item holds no furni";
            return;
        }

        if (copies.size() > maxAmount) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "amount exceeds rcon grant ceiling";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        List<UserItem> created;
        try {
            created = RconFurniDelivery.createAll(environment.getItemManager(), userInfo.getId(), copies);
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a catalog item over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give catalog item";
            return;
        }

        if (created == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "catalog item could not be given";
            return;
        }

        this.message = RconFurniDelivery.deliver(environment, userInfo.getId(), created) ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given. */
    static String check(GiveCatalogItemJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.catalog_item_id <= 0) {
            return "invalid catalog item";
        }

        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    /** Why this part of an offer cannot be given here, or null when it is plain furni. */
    static String checkContent(Item baseItem) {
        FurnitureType type = baseItem.getType();
        if (type != FurnitureType.FLOOR && type != FurnitureType.WALL) {
            return "catalog item holds more than furni";
        }

        Class<?> interaction = baseItem.getInteractionType() == null
                ? null
                : baseItem.getInteractionType().getType();
        if (interaction != null
                && (InteractionGuildFurni.class.isAssignableFrom(interaction)
                        || InteractionGuildGate.class.isAssignableFrom(interaction))) {
            return "group furni cannot be given";
        }

        return null;
    }

    static class GiveCatalogItemJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The offer's id (catalog_items.id). */
        public int catalog_item_id = -1;

        /** How many times the offer is given; default 1. */
        public int amount = 1;
    }
}
