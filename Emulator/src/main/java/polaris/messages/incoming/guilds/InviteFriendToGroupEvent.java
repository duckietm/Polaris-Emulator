package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** Invite a friend to a group (AIR 2711): {@code int groupId, int userId}; answered with 2326. */
public class InviteFriendToGroupEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int groupId = this.packet.readInt();
        int userId = this.packet.readInt();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.inviteFriend(this.client.getUser(), groupId, userId);
    }
}
