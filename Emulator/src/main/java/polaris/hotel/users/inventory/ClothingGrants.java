package polaris.hotel.users.inventory;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.hotel.catalog.ClothItem;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertKeys;
import polaris.messages.outgoing.users.UserClothesComposer;

/**
 * Clothing furni (interaction {@code clothing}, defined in {@code catalog_clothing}) unlock figure sets for the
 * avatar editor. The room redeem and the catalogue purchase both grant through here.
 */
public final class ClothingGrants {
    private static final Logger LOGGER = LoggerFactory.getLogger(ClothingGrants.class);

    /**
     * On: bought clothing unlocks straight away. Off (the default, as in the original): it arrives as furni that
     * unlocks once placed and used ("Use & Bind Clothing").
     */
    public static final String UNLOCK_ON_PURCHASE_KEY = "hotel.catalog.clothing.unlock_on_purchase";

    private ClothingGrants() {}

    /** The clothing a furni unlocks: its catalog_clothing row by name, or null when it has none. */
    public static ClothItem definitionOf(UserItem item, Function<String, ClothItem> clothingByName) {
        // A furni with a clothing definition is clothing, whatever its interaction type (as in the official client).
        if (item == null || item.getBaseItem() == null) return null;

        return clothingByName.apply(item.getBaseItem().getName());
    }

    /**
     * Stores the clothing for the user and adds its sets to the wardrobe in memory. False (and nothing changed) when
     * the database refused it.
     */
    public static boolean grant(User user, ClothItem clothing, DataSource dataSource) {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_clothing (user_id, clothing_id) VALUES (?, ?)")) {
            statement.setInt(1, user.getUserInfo().getId());
            statement.setInt(2, clothing.id);

            if (statement.executeUpdate() <= 0) return false;
        } catch (SQLException e) {
            LOGGER.error(
                    "Could not grant clothing {} to user {}",
                    clothing.id,
                    user.getUserInfo().getId(),
                    e);
            return false;
        }

        WardrobeComponent wardrobe = user.getInventory().getWardrobeComponent();
        wardrobe.getClothing().add(clothing.id);
        for (int setId : clothing.setId) wardrobe.getClothingSets().add(setId);

        return true;
    }

    /**
     * Unlocks the clothing among freshly bought items: each one the user does not own yet is granted and taken out
     * of {@code items}; the caller deletes the returned furni. Clothing the user already owns (or a second copy in
     * the same purchase) stays a furni, so it can still be traded. Only with {@value #UNLOCK_ON_PURCHASE_KEY} on.
     */
    public static List<UserItem> unlockOnPurchase(
            User user,
            Collection<UserItem> items,
            BooleanSupplier enabled,
            Function<String, ClothItem> clothingByName,
            Supplier<DataSource> dataSource) {
        if (user == null || items == null || items.isEmpty()) return List.of();

        try {
            // Off by default (the original flow); nothing is looked up then.
            if (!enabled.getAsBoolean()) return List.of();

            Function<UserItem, ClothItem> definition = item -> definitionOf(item, clothingByName);
            if (items.stream().allMatch(item -> definition.apply(item) == null)) return List.of();

            IntSet owned = new IntOpenHashSet(
                    user.getInventory().getWardrobeComponent().getClothing());
            List<UserItem> unlocked = new ArrayList<>();

            for (UserItem item : pickUnlockable(items, definition, owned::contains)) {
                if (grant(user, definition.apply(item), dataSource.get())) unlocked.add(item);
            }

            if (unlocked.isEmpty()) return List.of();

            items.removeAll(unlocked);
            user.getClient().sendResponse(new UserClothesComposer(user));
            user.getClient().sendResponse(new BubbleAlertComposer(BubbleAlertKeys.FIGURESET_REDEEMED.key));

            return unlocked;
        } catch (RuntimeException e) {
            // The purchase is paid: a failed unlock leaves the clothing as furni to redeem, never undoes the order.
            LOGGER.error(
                    "Could not unlock bought clothing for user {}",
                    user.getUserInfo().getId(),
                    e);
            return List.of();
        }
    }

    /** The items to unlock: clothing with a definition the user does not own, one item per clothing. */
    static List<UserItem> pickUnlockable(
            Collection<UserItem> items, Function<UserItem, ClothItem> definition, IntPredicate owned) {
        IntSet picked = new IntOpenHashSet();
        List<UserItem> result = new ArrayList<>();

        for (UserItem item : items) {
            ClothItem clothing = definition.apply(item);

            if (clothing == null || owned.test(clothing.id) || !picked.add(clothing.id)) continue;

            result.add(item);
        }

        return result;
    }
}
