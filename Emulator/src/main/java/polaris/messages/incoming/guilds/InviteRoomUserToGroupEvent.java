package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** Invite a user in the room to the room's group (AIR 1451): {@code int userId}; answered with 2326. */
public class InviteRoomUserToGroupEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.inviteRoomUser(this.client.getUser(), userId);
    }
}
