package polaris.hotel.catalog.marketplace;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.IntSupplier;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.core.ConfigurationManager;

/**
 * Private marketplace offers: an item put on sale for one player alone. It is an ordinary marketplace offer with a
 * {@code recipient_id}, posted under the usual rules, kept out of the public search and price statistics, and bought
 * through the usual buy packet by its recipient only. Off unless {@value #ENABLED_KEY} is on; with
 * {@value #FRIENDS_ONLY_KEY} on (the default) the recipient must be a friend of the seller.
 */
public final class PrivateMarketplace {
    public static final int OK = 0;
    public static final int DISABLED = 1;
    public static final int NO_SUCH_USER = 2;
    public static final int NOT_ALLOWED = 3;
    public static final int NOT_SELLABLE = 4;
    public static final int BAD_PRICE = 5;
    public static final int FAILED = 6;

    public static final String ENABLED_KEY = "hotel.marketplace.private.enabled";
    public static final String FRIENDS_ONLY_KEY = "hotel.marketplace.private.friends_only";

    /** The most offers one player is shown at once. */
    static final int MAX_LISTED = 100;

    private static final Logger LOGGER = LoggerFactory.getLogger(PrivateMarketplace.class);

    private static final String RECIPIENT_SQL = "SELECT id FROM users WHERE username = ? LIMIT 1";

    private static final String OFFERS_SQL = """
            SELECT marketplace_items.id, marketplace_items.price, marketplace_items.timestamp,
                items_base.type, items_base.sprite_id, users.username
            FROM marketplace_items
            INNER JOIN items ON marketplace_items.item_id = items.id
            INNER JOIN items_base ON items.item_id = items_base.id
            INNER JOIN users ON marketplace_items.user_id = users.id
            WHERE marketplace_items.recipient_id = ? AND marketplace_items.state = 1
                AND marketplace_items.nft = 0 AND marketplace_items.timestamp >= ?
            ORDER BY marketplace_items.timestamp DESC
            LIMIT ?
            """;

    /** One private offer as its recipient sees it: the price with commission, as the public search shows it. */
    public record Offer(int offerId, int buyerPrice, int furniType, int spriteId, String sellerName, int minutesLeft) {}

    private PrivateMarketplace() {}

    public static boolean enabled(ConfigurationManager config) {
        return config != null && config.getBoolean(ENABLED_KEY, false);
    }

    public static boolean friendsOnly(ConfigurationManager config) {
        return config == null || config.getBoolean(FRIENDS_ONLY_KEY, true);
    }

    /** Whether {@code buyerId} may buy an offer made to {@code recipientId} (0 for a public offer). */
    public static boolean mayBuy(int recipientId, int buyerId) {
        return recipientId <= 0 || recipientId == buyerId;
    }

    /**
     * Checks a private offer and posts it: refused while off, for an unknown or unwelcome recipient (the seller
     * themselves, or a stranger while friends only), an item that may not be sold, or a price out of range.
     *
     * @param recipientId the recipient's user id, 0 when no user carries the name
     * @param isFriend whether a user id is a friend of the seller
     * @param post puts the offer up; false when that failed
     */
    public static int make(
            boolean enabled,
            boolean friendsOnly,
            int sellerId,
            int recipientId,
            boolean sellable,
            int price,
            IntPredicate isFriend,
            IntSupplier post) {
        if (!enabled) return DISABLED;
        if (recipientId <= 0) return NO_SUCH_USER;
        if (recipientId == sellerId) return NOT_ALLOWED;
        if (friendsOnly && !isFriend.test(recipientId)) return NOT_ALLOWED;
        if (!sellable) return NOT_SELLABLE;
        if (!MarketPlace.isValidListingPrice(price)) return BAD_PRICE;

        return post.getAsInt() == OK ? OK : FAILED;
    }

    /** The minutes an offer posted at {@code postedAt} still shows, never below 0. */
    static int minutesLeft(int postedAt, int now) {
        long left = (long) postedAt + MarketplaceOffersQuery.LISTING_WINDOW_SECONDS - now;
        return left <= 0 ? 0 : (int) ((left + 59) / 60);
    }

    /** The id of the user called {@code username}, 0 when there is none. */
    public static int recipientId(DataSource dataSource, String username) {
        if (dataSource == null || username == null || username.isBlank()) return 0;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(RECIPIENT_SQL)) {
            statement.setString(1, username.trim());
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("id") : 0;
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return 0;
        }
    }

    /** The open private offers made to {@code recipientId}, newest first. */
    public static List<Offer> offersFor(DataSource dataSource, int recipientId, int now) {
        List<Offer> offers = new ArrayList<>();
        if (dataSource == null || recipientId <= 0) return offers;

        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(OFFERS_SQL)) {
            statement.setInt(1, recipientId);
            statement.setInt(2, now - MarketplaceOffersQuery.LISTING_WINDOW_SECONDS);
            statement.setInt(3, MAX_LISTED);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    offers.add(new Offer(
                            set.getInt("id"),
                            MarketPlace.calculateCommision(set.getInt("price")),
                            "i".equalsIgnoreCase(set.getString("type")) ? 2 : 1,
                            set.getInt("sprite_id"),
                            set.getString("username"),
                            minutesLeft(set.getInt("timestamp"), now)));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return offers;
    }
}
