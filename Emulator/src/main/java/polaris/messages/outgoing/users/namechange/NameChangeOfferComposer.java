package polaris.messages.outgoing.users.namechange;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Polaris' header 10317: the paid name change offer - the price in credits (-1 while not offered), the days until one
 * can be bought again, and whether the user may already change their name.
 */
public class NameChangeOfferComposer extends MessageComposer {
    private final int credits;
    private final int daysLeft;
    private final boolean allowed;

    public NameChangeOfferComposer(int credits, int daysLeft, boolean allowed) {
        this.credits = credits;
        this.daysLeft = daysLeft;
        this.allowed = allowed;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.NameChangeOfferComposer);
        this.response.appendInt(this.credits);
        this.response.appendInt(this.daysLeft);
        this.response.appendBoolean(this.allowed);
        return this.response;
    }
}
