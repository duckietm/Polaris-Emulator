package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.messages.incoming.MessageHandler;

/** Saves who may invite the player (AIR 2041, sent as 9499): {@code int mode (0 friends, 1 relationship, 2 nobody)}; answered with 3946. */
public class SaveGroupInvitationSettingsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int mode = this.packet.readInt();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.saveSettings(this.client.getUser(), mode);
    }
}
