package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** Reject every pending group invitation (AIR 757, no fields); answered with 2354 action 3. */
public class RejectAllGroupInvitationsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.rejectAll(this.client.getUser());
    }
}
