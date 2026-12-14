package polaris.messages.outgoing.gamecenter.basejump;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * FastFood (BaseJump) no longer runs in the emulator; it is played from the CMS.
 * Kept only so plugins compiled against it still load.
 */
@Deprecated
public class BaseJumpUnloadGameComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.BaseJumpUnloadGameComposer);
        this.response.appendInt(3);
        this.response.appendString("basejump");
        return this.response;
    }
}
