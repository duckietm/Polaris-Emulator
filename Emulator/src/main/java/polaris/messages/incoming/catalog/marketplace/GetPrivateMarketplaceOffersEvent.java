package polaris.messages.incoming.catalog.marketplace;

import java.util.List;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.catalog.marketplace.MarketPlace;
import polaris.hotel.catalog.marketplace.PrivateMarketplace;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.marketplace.PrivateMarketplaceOffersComposer;

/** Polaris' header 10322: the open private offers made to the user, answered by 10323 (empty while off). */
public class GetPrivateMarketplaceOffersEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        List<PrivateMarketplace.Offer> offers = List.of();
        if (MarketPlace.MARKETPLACE_ENABLED && PrivateMarketplace.enabled(WiredPlatform.configuration())) {
            Database database = WiredPlatform.database();
            offers = PrivateMarketplace.offersFor(
                    database == null ? null : database.getDataSource(),
                    user.getUserInfo().getId(),
                    WiredPlatform.unixTimestamp());
        }

        this.client.sendResponse(new PrivateMarketplaceOffersComposer(offers));
    }
}
