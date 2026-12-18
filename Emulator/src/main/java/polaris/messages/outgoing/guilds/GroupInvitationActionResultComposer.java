package polaris.messages.outgoing.guilds;

import polaris.hotel.guilds.invitations.GroupSummary;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Result of an invitation action (AIR 2354): {@code int invitationId, int groupId, int action (0 accept, 1 reject, 2
 * cancel, 3 reject all), int resultCode, bool invitationStillExists, bool hasPendingCount [int pendingCount], bool
 * hasGroup [GroupSummary]}.
 */
public class GroupInvitationActionResultComposer extends MessageComposer {
    public static final int ACCEPT = 0;
    public static final int REJECT = 1;
    public static final int CANCEL = 2;
    public static final int REJECT_ALL = 3;

    private final int invitationId;
    private final int groupId;
    private final int action;
    private final int resultCode;
    private final boolean stillExists;
    private final int pendingCount;
    private final GroupSummary group;

    /** {@code pendingCount} below 0 sends no count, a null {@code group} no group. */
    public GroupInvitationActionResultComposer(
            int invitationId,
            int groupId,
            int action,
            int resultCode,
            boolean stillExists,
            int pendingCount,
            GroupSummary group) {
        this.invitationId = invitationId;
        this.groupId = groupId;
        this.action = action;
        this.resultCode = resultCode;
        this.stillExists = stillExists;
        this.pendingCount = pendingCount;
        this.group = group;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupInvitationActionResultComposer);
        this.response.appendInt(this.invitationId);
        this.response.appendInt(this.groupId);
        this.response.appendInt(this.action);
        this.response.appendInt(this.resultCode);
        this.response.appendBoolean(this.stillExists);
        this.response.appendBoolean(this.pendingCount >= 0);
        if (this.pendingCount >= 0) this.response.appendInt(this.pendingCount);
        this.response.appendBoolean(this.group != null);
        if (this.group != null) this.group.serialize(this.response);
        return this.response;
    }
}
