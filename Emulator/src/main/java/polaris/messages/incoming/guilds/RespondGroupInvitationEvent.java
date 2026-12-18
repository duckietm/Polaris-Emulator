package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** Accept or reject a group invitation (AIR 187): {@code int invitationId, int answer (0 accept, 1 reject)}; answered with 2354. */
public class RespondGroupInvitationEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int invitationId = this.packet.readInt();
        int answer = this.packet.readInt();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.respond(this.client.getUser(), invitationId, answer);
    }
}
