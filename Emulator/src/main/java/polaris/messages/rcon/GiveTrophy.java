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
import polaris.hotel.items.interactions.InteractionTrophy;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;

/**
 * Puts a trophy into a user's inventory with an engraved text, online or offline (a CMS game reward). It is engraved
 * as the shop engraves one: owner name, date and the word-filtered text, cut at {@code hotel.trophies.length.max}.
 */
public class GiveTrophy extends RCONMessage<GiveTrophy.GiveTrophyJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveTrophy.class);

    static final int DEFAULT_MAXIMUM_LENGTH = 300;

    public GiveTrophy() {
        super(GiveTrophyJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveTrophyJSON json) {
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
                || !InteractionTrophy.class.isAssignableFrom(
                        baseItem.getInteractionType().getType())) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "item is not a trophy";
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo info = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (info == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        int maximum = Emulator.getConfig().getInt("hotel.trophies.length.max", DEFAULT_MAXIMUM_LENGTH);
        String text = environment.getWordFilter().filter(clean(json.text, maximum), user);

        UserItem created;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            created = itemManager.createItem(
                    connection,
                    info.getId(),
                    baseItem,
                    0,
                    0,
                    GiveBadgeDisplay.engraving(info.getUsername(), LocalDate.now(), text));
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a trophy over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give trophy";
            return;
        }

        if (created == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "trophy could not be given";
            return;
        }

        this.message = RconFurniDelivery.deliver(environment, info.getId(), List.of(created)) ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given (the furni is looked up later). */
    static String check(GiveTrophyJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        if (json.text != null && json.text.chars().anyMatch(c -> Character.isISOControl(c) && c != '\n')) {
            return "invalid text";
        }

        boolean hasName = json.item_name != null && !json.item_name.isBlank();
        return json.itemid > 0 || hasName ? null : "invalid item";
    }

    /** The text as it is engraved: no tabs (they separate the fields), at most {@code maximum} characters. */
    static String clean(String text, int maximum) {
        String value = text == null ? "" : text.replace("\t", "").strip();
        return value.length() > maximum ? value.substring(0, maximum) : value;
    }

    static class GiveTrophyJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The engraved text (default empty); word-filtered, cut at hotel.trophies.length.max. */
        @Size(max = 1000, message = "invalid text")
        public String text = "";

        /** The trophy's base item id (items_base.id); or leave it out and give item_name. */
        public int itemid = -1;

        /** The trophy's classname (items_base.item_name), when no item id is given. */
        @Size(max = 128, message = "invalid item")
        public String item_name = "";
    }
}
