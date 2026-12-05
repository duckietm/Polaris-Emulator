package polaris.messages.outgoing.users.namechange;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10319: the answer to buying a name change, a result code of {@code PaidNameChange}. */
public class NameChangeBoughtComposer extends MessageComposer {
    private final int result;

    public NameChangeBoughtComposer(int result) {
        this.result = result;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.NameChangeBoughtComposer);
        this.response.appendInt(this.result);
        return this.response;
    }
}
