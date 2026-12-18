package polaris.messages.outgoing.guilds;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Result of inviting a friend or a room user (AIR 2326): {@code int groupId, int userId, int resultCode}. */
public class GroupInvitationSentComposer extends MessageComposer {
    private final int groupId;
    private final int userId;
    private final int resultCode;

    public GroupInvitationSentComposer(int groupId, int userId, int resultCode) {
        this.groupId = groupId;
        this.userId = userId;
        this.resultCode = resultCode;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupInvitationSentComposer);
        this.response.appendInt(this.groupId);
        this.response.appendInt(this.userId);
        this.response.appendInt(this.resultCode);
        return this.response;
    }
}
