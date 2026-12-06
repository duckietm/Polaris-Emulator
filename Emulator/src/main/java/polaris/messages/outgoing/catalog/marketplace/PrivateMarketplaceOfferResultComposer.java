package polaris.messages.outgoing.catalog.marketplace;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10321: the result of a private offer, a {@code PrivateMarketplace} result code. */
public class PrivateMarketplaceOfferResultComposer extends MessageComposer {
    private final int result;

    public PrivateMarketplaceOfferResultComposer(int result) {
        this.result = result;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.PrivateMarketplaceOfferResultComposer);
        this.response.appendInt(this.result);
        return this.response;
    }
}
