package polaris.messages.outgoing.guilds;

import polaris.hotel.guilds.invitations.GroupInvitation;
import polaris.hotel.guilds.invitations.GroupSummary;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Group invitation added or removed (AIR 1022): {@code int changeType (0 added, 1 removed), int invitationId, int
 * groupId, int pendingCount}, and for an added one {@code int roomId, GroupSummary, int inviterId (0 = WIRED), string
 * inviterName}.
 */
public class GroupInvitationChangedComposer extends MessageComposer {
    public static final int ADDED = 0;
    public static final int REMOVED = 1;

    private final int changeType;
    private final GroupInvitation invitation;
    private final int pendingCount;
    private final GroupSummary group;

    private GroupInvitationChangedComposer(
            int changeType, GroupInvitation invitation, int pendingCount, GroupSummary group) {
        this.changeType = changeType;
        this.invitation = invitation;
        this.pendingCount = pendingCount;
        this.group = group;
    }

    public static GroupInvitationChangedComposer added(
            GroupInvitation invitation, GroupSummary group, int pendingCount) {
        return new GroupInvitationChangedComposer(ADDED, invitation, pendingCount, group);
    }

    public static GroupInvitationChangedComposer removed(GroupInvitation invitation, int pendingCount) {
        return new GroupInvitationChangedComposer(REMOVED, invitation, pendingCount, null);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupInvitationChangedComposer);
        this.response.appendInt(this.changeType);
        this.response.appendInt(this.invitation.id());
        this.response.appendInt(this.invitation.guildId());
        this.response.appendInt(this.pendingCount);
        if (this.changeType == ADDED) {
            this.response.appendInt(this.invitation.roomId());
            this.group.serialize(this.response);
            this.response.appendInt(this.invitation.inviterId());
            this.response.appendString(this.invitation.inviterName());
        }
        return this.response;
    }
}
