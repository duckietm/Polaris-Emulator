package polaris.messages.incoming.catalog.marketplace;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.catalog.marketplace.MarketplaceItemInfoComposer;

/**
 * GetMarketplaceItemStats (3288): the offer details panel asks for the price history of a furni.
 * The client sends the item category (1 floor, 2 wall, 3 unique) and the sprite id, and drops any
 * answer whose category and sprite id differ from what it asked for, so both are echoed back.
 * A client that tells posters apart adds the poster's number after them.
 */
public class RequestItemInfoEvent extends MessageHandler {
    private static final int POSTER_NUMBER_MAX = 32;

    @Override
    public void handle() throws Exception {
        int category = this.packet.readInt();
        int id = this.packet.readInt();

        if (!MarketplaceInputGuard.isPositiveId(id)) {
            return;
        }

        String posterNumber = "";
        if (this.packet.bytesAvailable() > 0) {
            posterNumber = this.packet.readString();
        }
        if (posterNumber.length() > POSTER_NUMBER_MAX) posterNumber = "";

        this.client.sendResponse(new MarketplaceItemInfoComposer(category, id, posterNumber));
    }
}
