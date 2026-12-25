package polaris.messages.outgoing.camera;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** A photo purchase that did not go through, so the checkout can be used again at once. The reason is a separate alert. */
public class CameraPurchaseFailedComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.CameraPurchaseFailedComposer);
        return this.response;
    }
}
