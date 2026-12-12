package polaris.messages.rcon;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

/** Furni given over RCON (givefurni, givecatalogitem): written all or none, then shown to an online owner. */
final class RconFurniDelivery {
    private RconFurniDelivery() {}

    /**
     * Writes one row per copy for the user in one transaction. Returns null when a copy is refused (the web-api box
     * limit, or a row the database would not write): then nothing is given.
     */
    static List<UserItem> createAll(ItemManager itemManager, int userId, List<Item> copies) throws SQLException {
        List<UserItem> created = new ArrayList<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                for (Item baseItem : copies) {
                    UserItem item = itemManager.createItem(connection, userId, baseItem, 0, 0, "");
                    if (item == null) {
                        connection.rollback();
                        return null;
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
        }
        return created;
    }

    /**
     * Puts the furni in the user's open inventory; true when the user is online. The user is looked up now: one who
     * logged in while the rows were written gets them at once, and the inventory is keyed by item id, so one that
     * already loaded them from the database is not doubled.
     */
    static boolean deliver(GameEnvironment environment, int userId, List<UserItem> created) {
        User online = environment.getUserManager().getUser(userId);
        if (online == null) {
            return false;
        }

        online.getInventory().getItemsComponent().addItems(created);
        if (online.getClient() != null) {
            online.getClient().sendResponse(new AddUserItemComposer(created));
            online.getClient().sendResponse(new InventoryRefreshComposer());
        }
        return true;
    }
}
