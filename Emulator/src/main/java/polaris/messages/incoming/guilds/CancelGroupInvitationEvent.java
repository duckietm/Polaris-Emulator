package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** A group owner or admin cancels an invitation (AIR 2411): {@code int groupId, int invitationId}; answered with 2354. */
public class CancelGroupInvitationEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int groupId = this.packet.readInt();
        int invitationId = this.packet.readInt();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.cancel(this.client.getUser(), groupId, invitationId);
    }
}
