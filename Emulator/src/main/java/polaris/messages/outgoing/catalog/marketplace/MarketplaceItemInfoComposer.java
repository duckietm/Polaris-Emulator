package polaris.messages.outgoing.catalog.marketplace;

import polaris.hotel.catalog.marketplace.MarketPlace;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** MarketplaceItemStats (725): average price, offer count and the 30-day history of one furni. */
public class MarketplaceItemInfoComposer extends MessageComposer {
    /** The floor-item category, what the composer echoed before the request's category was read. */
    public static final int CATEGORY_FLOOR = 1;

    private final int category;
    private final int itemId;
    private final String posterNumber;

    public MarketplaceItemInfoComposer(int itemId) {
        this(CATEGORY_FLOOR, itemId);
    }

    public MarketplaceItemInfoComposer(int category, int itemId) {
        this(category, itemId, "");
    }

    /** @param posterNumber which poster the figures are for; empty for any other furni. */
    public MarketplaceItemInfoComposer(int category, int itemId, String posterNumber) {
        this.category = category;
        this.itemId = itemId;
        this.posterNumber = posterNumber;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.MarketplaceItemInfoComposer);
        MarketPlace.serializeItemInfo(this.category, this.itemId, this.posterNumber, this.response);
        return this.response;
    }

    public int getCategory() {
        return category;
    }

    public int getItemId() {
        return itemId;
    }
}
