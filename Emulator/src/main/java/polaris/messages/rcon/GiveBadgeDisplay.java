package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.interactions.InteractionBadgeDisplay;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.inventory.BadgesComponent;

/**
 * Puts a badge display furni into a user's inventory with a badge of the CMS's choice in it, online or offline (a CMS
 * game reward). It is engraved as the shop engraves one (owner name, date, badge code); the user need not own the
 * badge, since the CMS chose it.
 */
public class GiveBadgeDisplay extends RCONMessage<GiveBadgeDisplay.GiveBadgeDisplayJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveBadgeDisplay.class);

    public GiveBadgeDisplay() {
        super(GiveBadgeDisplayJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveBadgeDisplayJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        ItemManager itemManager = environment.getItemManager();
        Item baseItem =
                json.itemid > 0 ? itemManager.getItem(json.itemid) : itemManager.getItem(json.item_name.strip());
        if (baseItem == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "item not found";
            return;
        }

        if (baseItem.getInteractionType() == null
                || !InteractionBadgeDisplay.class.isAssignableFrom(
                        baseItem.getInteractionType().getType())) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "item is not a badge display";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        UserItem created;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            created = itemManager.createItem(
                    connection,
                    info.getId(),
                    baseItem,
                    0,
                    0,
                    engraving(info.getUsername(), LocalDate.now(), json.badge.strip()));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a badge display over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give badge display";
            return;
        }

        if (created == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "badge display could not be given";
            return;
        }

        this.message = RconFurniDelivery.deliver(environment, info.getId(), List.of(created)) ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given (the furni is looked up later). */
    static String check(GiveBadgeDisplayJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.badge == null || !BadgesComponent.isValidBadgeCode(json.badge.strip())) {
            return "invalid badge";
        }

        boolean hasName = json.item_name != null && !json.item_name.isBlank();
        return json.itemid > 0 || hasName ? null : "invalid item";
    }

    /** "owner TAB day-month-year TAB badge", as the shop writes it and the badge display reads it. */
    static String engraving(String username, LocalDate date, String badge) {
        return username + (char) 9 + date.getDayOfMonth() + "-" + date.getMonthValue() + "-" + date.getYear() + (char) 9
                + badge;
    }

    static class GiveBadgeDisplayJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The badge code shown in the display, e.g. "ACH_Login5". */
        @Size(max = 32, message = "invalid badge")
        public String badge;

        /** The badge display's base item id (items_base.id); or leave it out and give item_name. */
        public int itemid = -1;

        /** The badge display's classname (items_base.item_name), when no item id is given. */
        @Size(max = 128, message = "invalid item")
        public String item_name = "";
    }
}
