package polaris.messages.outgoing.catalog.marketplace;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * The answer to a marketplace purchase, in the order clients read it: result, new offer id, new price, requested offer
 * id. The constructor keeps its old arguments (result, new offer id, requested offer id, price); it used to write the
 * requested offer id where clients read the new price, so a sold-out or re-priced offer was matched to the wrong row.
 */
public class MarketplaceBuyErrorComposer extends MessageComposer {
    public static final int REFRESH = 1;
    public static final int SOLD_OUT = 2;
    public static final int UPDATES = 3;
    public static final int NOT_ENOUGH_CREDITS = 4;

    private final int errorCode;
    private final int unknown;
    private final int offerId;
    private final int price;

    public MarketplaceBuyErrorComposer(int errorCode, int unknown, int offerId, int price) {
        this.errorCode = errorCode;
        this.unknown = unknown;
        this.offerId = offerId;
        this.price = price;
    }

    /** The cheapest offer of the same furni now stands in for the requested one, at its own price. */
    public static MarketplaceBuyErrorComposer updated(int newOfferId, int newPrice, int requestedOfferId) {
        return new MarketplaceBuyErrorComposer(UPDATES, newOfferId, requestedOfferId, newPrice);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.MarketplaceBuyErrorComposer);
        this.response.appendInt(this.errorCode); // result
        this.response.appendInt(this.unknown); // newOfferId
        this.response.appendInt(this.price); // newPrice
        this.response.appendInt(this.offerId); // requestedOfferId
        return this.response;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public int getUnknown() {
        return unknown;
    }

    public int getOfferId() {
        return offerId;
    }

    public int getPrice() {
        return price;
    }
}
