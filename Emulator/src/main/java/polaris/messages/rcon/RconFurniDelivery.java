package polaris.messages.rcon;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

/** Furni given over RCON (givefurni, givecatalogitem, sendgift): written all or none, then shown to an online owner. */
final class RconFurniDelivery {
    private RconFurniDelivery() {}

    private static Connection openConnection() throws SQLException {
        return Emulator.getDatabase().getDataSource().getConnection();
    }

    /**
     * Writes one row per copy for the user in one transaction. Returns null when a copy is refused (the web-api box
     * limit, or a row the database would not write): then nothing is given.
     */
    static List<UserItem> createAll(ItemManager itemManager, int userId, List<Item> copies) throws SQLException {
        List<UserItem> created = new ArrayList<>();
        try (Connection connection = openConnection()) {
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
     * Writes a gift for the user in one transaction: the furni it holds ({@code content}, none for a currency gift),
     * owned by no one until the gift is opened, then the wrapper whose data {@code wrapperData} makes from the
     * content's item id (0 without content). Returns null when a row is refused (the web-api box limit, or a row the
     * database would not write): then nothing is written, where before a content row could stay behind without a gift.
     */
    static UserItem createGift(
            ItemManager itemManager, int userId, Item content, Item wrapper, IntFunction<String> wrapperData)
            throws SQLException {
        try (Connection connection = openConnection()) {
            boolean autoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            try {
                int contentId = 0;
                if (content != null) {
                    UserItem item = itemManager.createGiftContent(connection, userId, content, 0, 0, "");
                    if (item == null) {
                        connection.rollback();
                        return null;
                    }
                    contentId = item.getId();
                }

                UserItem gift = itemManager.createItem(connection, userId, wrapper, 0, 0, wrapperData.apply(contentId));
                if (gift == null) {
                    connection.rollback();
                    return null;
                }
                connection.commit();
                return gift;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(autoCommit);
            }
        }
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
