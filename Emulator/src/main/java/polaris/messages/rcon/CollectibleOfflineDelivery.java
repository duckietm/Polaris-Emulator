package polaris.messages.rcon;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import polaris.hotel.collectibles.CollectibleData;
import polaris.hotel.collectibles.CollectibleData.Product;
import polaris.hotel.collectibles.CollectiblesRuntime;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.users.UserItem;
import polaris.hotel.users.inventory.EffectsComponent;

/**
 * What a collectible hands out (furni, badge or effect), written for an offline user so it is there at the next login.
 * Nothing is sent. A badge the user already has, or an effect they own for good, is not given twice.
 */
final class CollectibleOfflineDelivery {
    private CollectibleOfflineDelivery() {}

    /** Returns the furni created, for the caller to put into the inventory of a user who logged in meanwhile. */
    static List<UserItem> deliver(int userId, List<Product> products, DataSource dataSource) throws SQLException {
        List<UserItem> furni = new ArrayList<>();
        for (Product product : products) {
            UserItem item = deliver(userId, product, dataSource);
            if (item != null) furni.add(item);
        }
        return furni;
    }

    /** One product's usable item for an offline user; the furni it created, else null. */
    static UserItem deliver(int userId, Product product, DataSource dataSource) throws SQLException {
        switch (product.productType()) {
            case CollectibleData.TYPE_FLOOR, CollectibleData.TYPE_WALL, CollectibleData.TYPE_CLOTHING -> {
                CollectiblesRuntime runtime = CollectiblesRuntime.installed();
                ItemManager items = runtime == null ? null : runtime.items();
                Integer baseId = numeric(product.itemTypeId());
                Item base = items == null || baseId == null ? null : items.getItem(baseId);
                return base == null ? null : items.createItem(userId, base, 0, 0, "");
            }
            case CollectibleData.TYPE_BADGE -> {
                if (!product.itemTypeId().isEmpty()) giveBadge(userId, product.itemTypeId(), dataSource);
            }
            case CollectibleData.TYPE_EFFECT -> {
                Integer effectId = numeric(product.itemTypeId());
                if (effectId != null) givePermanentEffect(userId, effectId, dataSource);
            }
            default -> {
                // chat styles and pets stay tokens only, as online
            }
        }
        return null;
    }

    private static Integer numeric(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    private static void giveBadge(int userId, String code, DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_badges (user_id, slot_id, badge_code) SELECT ?, 0, ? FROM DUAL "
                                + "WHERE NOT EXISTS (SELECT 1 FROM users_badges WHERE user_id = ? AND badge_code = ?)")) {
            statement.setInt(1, userId);
            statement.setString(2, code);
            statement.setInt(3, userId);
            statement.setString(4, code);
            statement.executeUpdate();
        }
    }

    /** As online: a permanent copy, unless the user already owns the effect for good. */
    private static void givePermanentEffect(int userId, int effectId, DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT duration FROM users_effects WHERE user_id = ? AND effect = ? LIMIT 1")) {
                statement.setInt(1, userId);
                statement.setInt(2, effectId);
                try (ResultSet set = statement.executeQuery()) {
                    if (set.next() && set.getInt("duration") <= 0) return;
                }
            }
            EffectsComponent.persistEffect(connection, userId, effectId, 0);
        }
    }
}
