package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

/**
 * Puts furni straight into a user's inventory, online or offline (a CMS game reward). The furni is named by its
 * base item id ({@code itemid}) or its classname ({@code item_name}); {@code amount} copies are written in one
 * transaction, so either all of them arrive or none. An online user sees them at once; an offline user finds them
 * at the next login.
 */
public class GiveFurni extends RCONMessage<GiveFurni.GiveFurniJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveFurni.class);

    /** The most copies one call may give, unless {@code rcon.givefurni.max_amount} says otherwise. */
    public static final int DEFAULT_MAX_AMOUNT = 100;

    public GiveFurni() {
        super(GiveFurniJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveFurniJSON json) {
        int maxAmount = RconGrantGuard.parseMaxAmount(
                Emulator.getConfig().getValue("rcon.givefurni.max_amount", String.valueOf(DEFAULT_MAX_AMOUNT)));
        String validationError = validate(json, maxAmount);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        ItemManager itemManager = environment.getItemManager();
        Item baseItem =
                json.itemid > 0 ? itemManager.getItem(json.itemid) : itemManager.getItem(json.item_name.strip());
        String furniError = checkFurni(baseItem);
        if (furniError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = furniError;
            return;
        }

        User user = environment.getUserManager().getUser(json.user_id);
        UserInfo userInfo = user != null ? user.getUserInfo() : UserManager.getOfflineUserInfo(json.user_id);
        if (userInfo == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        List<UserItem> created = new ArrayList<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (int i = 0; i < json.amount; i++) {
                    UserItem item = itemManager.createItem(connection, userInfo.getId(), baseItem, 0, 0, "");
                    if (item == null) {
                        // The web-api box limit, or an item the database refused: nothing is given.
                        connection.rollback();
                        this.status = RCONMessage.STATUS_ERROR;
                        this.message = "furni could not be given";
                        return;
                    }
                    created.add(item);
                }
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give furni over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give furni";
            return;
        }

        // Looked up again: a user who logged in while the rows were written gets them now, not at the next login.
        // The inventory is keyed by item id, so one that already loaded them from the database is not doubled.
        User online = environment.getUserManager().getUser(userInfo.getId());
        if (online != null) {
            online.getInventory().getItemsComponent().addItems(created);
            if (online.getClient() != null) {
                online.getClient().sendResponse(new AddUserItemComposer(created));
                online.getClient().sendResponse(new InventoryRefreshComposer());
            }
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given. */
    static String validate(GiveFurniJSON json, int maxAmount) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        boolean hasName = json.item_name != null && !json.item_name.isBlank();
        if (json.itemid <= 0 && !hasName) {
            return "invalid item";
        }

        return RconGrantGuard.validatePositiveAmount(json.amount, maxAmount, "amount");
    }

    /** Why this base item cannot be given as furni, or null when it can. */
    static String checkFurni(Item baseItem) {
        if (baseItem == null) {
            return "item not found";
        }

        FurnitureType type = baseItem.getType();
        if (type != FurnitureType.FLOOR && type != FurnitureType.WALL) {
            return "item is not furni";
        }

        return null;
    }

    static class GiveFurniJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        /** The base item id (items_base.id); used when above zero. */
        public int itemid = -1;

        /** The furni classname (items_base.item_name), when no item id is given. */
        @Size(max = 255, message = "invalid item")
        public String item_name = "";

        public int amount = 1;
    }
}
