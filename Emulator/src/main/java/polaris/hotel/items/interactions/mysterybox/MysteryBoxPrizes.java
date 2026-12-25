package polaris.hotel.items.interactions.mysterybox;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

/**
 * What comes out of a mystery box. The pool is catalog items, so a hotel builds it the way it builds
 * everything it sells: the row names a catalog item and the winner receives whatever that item
 * contains, bundles and all. A colour can have its own pool; rows with no colour belong to every box.
 */
public class MysteryBoxPrizes {
    private static final Logger LOGGER = LoggerFactory.getLogger(MysteryBoxPrizes.class);

    private static final MysteryBoxPrizes INSTANCE = new MysteryBoxPrizes();

    private MysteryBoxPrizes() {}

    public static MysteryBoxPrizes getInstance() {
        return INSTANCE;
    }

    /** One prize, as it is configured: which catalog item, and how likely it is. */
    public record Prize(int catalogItemId, int weight) {}

    /** The pool for a colour: its own rows plus the ones that belong to every colour. */
    public List<Prize> pool(String colour) {
        List<Prize> prizes = new ArrayList<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT catalog_item_id, weight FROM mystery_box_prizes WHERE enabled = 1"
                                + " AND (colour = ? OR colour = '')")) {
            statement.setString(1, colour == null ? "" : colour);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    prizes.add(new Prize(set.getInt("catalog_item_id"), Math.max(1, set.getInt("weight"))));
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Caught SQL exception", exception);
        }

        return prizes;
    }

    /**
     * Draws a prize for this player and hands it over. Returns the class id the client draws in the
     * window, or zero when the pool is empty or the catalog item behind it has gone.
     */
    public int award(User user, String colour) {
        if (user == null || user.getClient() == null) return 0;

        CatalogItem catalogItem = this.drawCatalogItem(colour);

        return catalogItem == null ? 0 : this.give(user, catalogItem).classId();
    }

    /** What a player won, as the reward window draws it. */
    record Won(String type, int classId) {}

    /** Draws a prize for this colour, or null when the pool is empty or the catalog item behind it has gone. */
    CatalogItem drawCatalogItem(String colour) {
        List<Prize> pool = this.pool(colour);

        if (pool.isEmpty()) return null;

        CatalogItem catalogItem = Emulator.getGameEnvironment()
                .getCatalogManager()
                .getCatalogItem(this.draw(pool).catalogItemId());

        return catalogItem == null || catalogItem.getBaseItems().isEmpty() ? null : catalogItem;
    }

    /** Hands over everything the catalog item contains. */
    Won give(User user, CatalogItem catalogItem) {
        String type = MysteryBoxSupport.PRIZE_TYPE_FLOOR;
        int classId = 0;
        boolean given = false;

        for (Item baseItem : catalogItem.getBaseItems()) {
            UserItem item = Emulator.getGameEnvironment()
                    .getItemManager()
                    .createItem(user.getUserInfo().getId(), baseItem, 0, 0, "");

            if (item == null) continue;

            user.getInventory().getItemsComponent().addItem(item);
            user.getClient().sendResponse(new AddUserItemComposer(item));

            if (classId == 0) {
                classId = baseItem.getSpriteId();
                if (baseItem.getType() == FurnitureType.WALL) type = MysteryBoxSupport.PRIZE_TYPE_WALL;
            }

            given = true;
        }

        if (given) user.getClient().sendResponse(new InventoryRefreshComposer());

        return new Won(type, classId);
    }

    /** Picks one prize, each as likely as its weight says. */
    Prize draw(List<Prize> pool) {
        int total = 0;

        for (Prize prize : pool) {
            total += prize.weight();
        }

        int roll = Emulator.getRandom().nextInt(Math.max(1, total));

        for (Prize prize : pool) {
            roll -= prize.weight();

            if (roll < 0) return prize;
        }

        return pool.getLast();
    }
}
