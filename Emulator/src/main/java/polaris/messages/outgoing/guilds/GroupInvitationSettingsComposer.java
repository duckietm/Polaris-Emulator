package polaris.messages.outgoing.guilds;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Group invitation setting (AIR 3946): {@code int resultCode, int mode (0 friends, 1 relationship, 2 nobody)}. */
public class GroupInvitationSettingsComposer extends MessageComposer {
    private final int resultCode;
    private final int mode;

    public GroupInvitationSettingsComposer(int resultCode, int mode) {
        this.resultCode = resultCode;
        this.mode = mode;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupInvitationSettingsComposer);
        this.response.appendInt(this.resultCode);
        this.response.appendInt(this.mode);
        return this.response;
    }
}
