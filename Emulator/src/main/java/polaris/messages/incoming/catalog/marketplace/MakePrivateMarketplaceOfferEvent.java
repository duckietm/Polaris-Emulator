package polaris.messages.incoming.catalog.marketplace;

import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;
import polaris.hotel.catalog.marketplace.MarketPlace;
import polaris.hotel.catalog.marketplace.MarketplaceTokenService;
import polaris.hotel.catalog.marketplace.PrivateMarketplace;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.marketplace.PrivateMarketplaceOfferResultComposer;

/**
 * Polaris' header 10320: put an inventory item on sale for one player alone (int item id, int price, string
 * recipient name), answered by 10321 with a {@link PrivateMarketplace} result code. The usual marketplace rules
 * hold: the marketplace must be on, the seller not trade locked, the item sellable and a selling token paid where
 * the hotel asks one.
 */
public class MakePrivateMarketplaceOfferEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(MakePrivateMarketplaceOfferEvent.class);

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public String getRatelimitGroup() {
        return "marketplace.mutation";
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        int price = this.packet.readInt();
        String recipientName = this.packet.readString();

        ConfigurationManager config = WiredPlatform.configuration();
        boolean enabled = MarketPlace.MARKETPLACE_ENABLED
                && PrivateMarketplace.enabled(config)
                && (user.getUserStats() == null || !user.getUserStats().isTradeLocked());

        UserItem item = MarketplaceInputGuard.isPositiveId(itemId)
                ? user.getInventory().getItemsComponent().getUserItem(itemId)
                : null;

        Database database = WiredPlatform.database();
        int sellerId = user.getUserInfo().getId();
        int recipientId = enabled
                ? PrivateMarketplace.recipientId(database == null ? null : database.getDataSource(), recipientName)
                : 0;

        int result = PrivateMarketplace.make(
                enabled,
                PrivateMarketplace.friendsOnly(config),
                sellerId,
                recipientId,
                item != null && item.getBaseItem().allowMarketplace(),
                price,
                id -> user.getMessenger() != null && user.getMessenger().getFriend(id) != null,
                () -> post(user, item, price, recipientId));

        this.client.sendResponse(new PrivateMarketplaceOfferResultComposer(result));
    }

    private int post(User user, UserItem item, int price, int recipientId) {
        // With selling tokens on, the offer costs one token; it comes back when the offer could not be posted.
        MarketplaceTokenService tokens = MarketplaceTokenService.installed();
        boolean paysToken = tokens != null && tokens.settings().enabled();
        int userId = user.getUserInfo().getId();
        try {
            if (paysToken && !tokens.spend(userId, 1)) return PrivateMarketplace.FAILED;

            if (MarketPlace.sellItemTo(this.client, item, price, recipientId)) return PrivateMarketplace.OK;

            if (paysToken) tokens.refund(userId, 1);
        } catch (SQLException e) {
            LOGGER.error("Private marketplace offer of user {} failed", userId, e);
        }
        return PrivateMarketplace.FAILED;
    }
}
