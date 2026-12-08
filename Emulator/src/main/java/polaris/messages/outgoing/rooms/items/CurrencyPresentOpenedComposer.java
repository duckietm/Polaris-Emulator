package polaris.messages.outgoing.rooms.items;

import polaris.hotel.items.GiftCurrency;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * The "present opened" reply of a gift that held currency: the same message as for a furni, with the product type
 * {@code c}, the currency type as the class id and Credits / Duckets as the product code. Nothing was placed, so the
 * placed item is 0 with no type. The amount follows the official fields; a client that does not know it stops before.
 */
public class CurrencyPresentOpenedComposer extends MessageComposer {
    public static final String CURRENCY_TYPE = "c";

    private final GiftCurrency currency;

    public CurrencyPresentOpenedComposer(GiftCurrency currency) {
        this.currency = currency;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PresentItemOpenedComposer);
        this.response.appendString(CURRENCY_TYPE);
        this.response.appendInt(this.currency.type());
        this.response.appendString(this.currency.productCode());
        this.response.appendInt(0);
        this.response.appendString("");
        this.response.appendBoolean(false);
        this.response.appendString("");
        this.response.appendInt(this.currency.amount());
        return this.response;
    }

    public GiftCurrency getCurrency() {
        return currency;
    }
}
