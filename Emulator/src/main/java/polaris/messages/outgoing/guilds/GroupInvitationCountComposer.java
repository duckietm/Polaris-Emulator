package polaris.messages.outgoing.guilds;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Group invitation count (AIR 1937): {@code int pendingCount}. Pushed after login; the client never asks. */
public class GroupInvitationCountComposer extends MessageComposer {
    private final int pendingCount;

    public GroupInvitationCountComposer(int pendingCount) {
        this.pendingCount = pendingCount;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupInvitationCountComposer);
        this.response.appendInt(this.pendingCount);
        return this.response;
    }
}
