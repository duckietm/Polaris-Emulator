package polaris.messages.outgoing.rooms.items;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10303: whether the teleports were paired ({@code TeleportRelinking.SUCCESS} = 0) or not. */
public class TeleportRelinkResultComposer extends MessageComposer {
    private final int result;

    public TeleportRelinkResultComposer(int result) {
        this.result = result;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.TeleportRelinkResultComposer);
        this.response.appendInt(this.result);
        return this.response;
    }
}
