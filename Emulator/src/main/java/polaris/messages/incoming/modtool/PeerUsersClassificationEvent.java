package polaris.messages.incoming.modtool;

import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.UserClassificationComposer;

/** ":uc hotel &lt;class&gt;" (staff only): the classified users online in the whole hotel. */
public class PeerUsersClassificationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        String wanted = this.packet.readString();

        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) return;

        this.client.sendResponse(new UserClassificationComposer(UserClassification.classify(
                ModToolAlertEvent.users().getOnlineUsers().values(), wanted, UserClassification.now())));
    }
}
