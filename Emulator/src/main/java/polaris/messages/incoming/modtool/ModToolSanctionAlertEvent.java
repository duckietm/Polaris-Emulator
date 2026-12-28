package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolPickedSanction;
import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModToolIssueHandledComposer;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

/** The "Alert" of the mod action window: warns the user, whatever the sanction ladder would say. */
public class ModToolSanctionAlertEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());
        int cfhTopic = this.packet.readInt();
        int issueId = 0;

        if (this.packet.bytesAvailable() > 0) {
            issueId = this.packet.readInt();
        }

        if (!ModToolTicketGuard.isPositiveId(userId)
                || !ModToolTicketGuard.isPositiveId(cfhTopic)
                || !ModToolInputGuard.isSafeMessage(message)) {
            return;
        }

        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) return;
        if (ModToolPermissions.refusesAction(this.client, Permission.ACC_MODTOOL_USER_ALERT, userId)) return;

        if (!ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
            this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
            return;
        }

        if (!ModToolPickedSanction.alert(this.client.getUser(), userId, message)) {
            tellNotApplied(this.client, userId);
            return;
        }

        ModToolTicketSanctionLog.log(this.client.getUser(), issueId, "ALERT", userId, cfhTopic);
        this.client.sendResponse(new ModeratorActionResultComposer(userId, true));
    }

    /** Tells the moderator that nothing was done, and that the user is not online when that is why. */
    static void tellNotApplied(GameClient client, int userId) {
        client.sendResponse(new ModeratorActionResultComposer(userId, false));

        if (ModToolAlertEvent.users().getUser(userId) != null) return;

        client.sendResponse(new ModToolIssueHandledComposer(Emulator.getTexts()
                .getValue("generic.user.not_found")
                .replace("%user%", Emulator.getConfig().getValue("hotel.player.name"))));
    }
}
