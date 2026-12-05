package polaris.messages.incoming.catalog.marketplace;

import polaris.hotel.catalog.marketplace.MarketPlace;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.marketplace.MarketplaceBuyErrorComposer;

public class BuyItemEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public String getRatelimitGroup() {
        return "marketplace.mutation";
    }

    @Override
    public void handle() throws Exception {
        int offerId = this.packet.readInt();

        if (!MarketplaceInputGuard.isPositiveId(offerId)) {
            return;
        }

        // Every other marketplace packet refuses while the marketplace is off; buying
        // was the one that did not, so offers could still be bought by id.
        if (!MarketPlace.MARKETPLACE_ENABLED) {
            this.client.sendResponse(
                    new MarketplaceBuyErrorComposer(MarketplaceBuyErrorComposer.SOLD_OUT, 0, offerId, 0));
            return;
        }

        // A trade-locked player cannot take furni out of the marketplace either.
        if (this.client.getUser().getUserStats() != null
                && this.client.getUser().getUserStats().isTradeLocked()) {
            this.client.sendResponse(
                    new MarketplaceBuyErrorComposer(MarketplaceBuyErrorComposer.REFRESH, 0, offerId, 0));
            return;
        }

        // Nothing is bought while the account's safety lock is on.
        if (this.client.getUser().refusesPurchaseWhileSafetyLocked()) {
            this.client.sendResponse(
                    new MarketplaceBuyErrorComposer(MarketplaceBuyErrorComposer.REFRESH, 0, offerId, 0));
            return;
        }

        MarketPlace.buyItem(offerId, this.client);
    }
}
