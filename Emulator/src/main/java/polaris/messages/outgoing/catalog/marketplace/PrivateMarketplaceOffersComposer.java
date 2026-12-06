package polaris.messages.outgoing.catalog.marketplace;

import java.util.List;
import polaris.hotel.catalog.marketplace.PrivateMarketplace;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Polaris' header 10323: the private offers made to the user - per offer its id, the price with commission, the
 * furni type (1 floor, 2 wall), the sprite id, the seller's name and the minutes it still stands.
 */
public class PrivateMarketplaceOffersComposer extends MessageComposer {
    private final List<PrivateMarketplace.Offer> offers;

    public PrivateMarketplaceOffersComposer(List<PrivateMarketplace.Offer> offers) {
        this.offers = offers == null ? List.of() : offers;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PrivateMarketplaceOffersComposer);
        this.response.appendInt(this.offers.size());
        for (PrivateMarketplace.Offer offer : this.offers) {
            this.response.appendInt(offer.offerId());
            this.response.appendInt(offer.buyerPrice());
            this.response.appendInt(offer.furniType());
            this.response.appendInt(offer.spriteId());
            this.response.appendString(offer.sellerName());
            this.response.appendInt(offer.minutesLeft());
        }
        return this.response;
    }
}
