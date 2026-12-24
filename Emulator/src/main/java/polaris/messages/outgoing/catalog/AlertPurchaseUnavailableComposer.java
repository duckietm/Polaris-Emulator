package polaris.messages.outgoing.catalog;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class AlertPurchaseUnavailableComposer extends MessageComposer {
    public static final int ILLEGAL = 0;
    public static final int REQUIRES_CLUB = 1;
    /**
     * Refused, and the buyer has just been told why in an alert or bubble of its own. A client that knows the code
     * only ends its purchase; any other shows its general message, as it did for {@link #ILLEGAL}.
     */
    public static final int ALREADY_TOLD = 2;

    private final int code;

    public AlertPurchaseUnavailableComposer(int code) {
        this.code = code;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.AlertPurchaseUnavailableComposer);
        this.response.appendInt(this.code);
        return this.response;
    }

    public int getCode() {
        return code;
    }
}
