package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.modtool.CfhTopic;
import polaris.hotel.modtool.ModToolDefaultSanction;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

/**
 * Official {@code DefaultSanctionMessageComposer} (1681): applies the default
 * sanction the window previews ({@link ModToolDefaultSanction}) to a single account, without closing a ticket.
 * The client (`ModActionCtrl` / our `ModToolsUserModActionView`) sends
 * {@code (userId, categoryId, message)} plus a trailing issue id when the action
 * was started from a ticket.
 */
public class ModToolDefaultSanctionEvent extends MessageHandler {

    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            return;
        }

        int userId = this.packet.readInt();
        int categoryId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());

        int issueId = 0;

        if (this.packet.bytesAvailable() > 0) {
            issueId = this.packet.readInt();
        }

        if (!ModToolTicketGuard.isPositiveId(userId) || !ModToolTicketGuard.isPositiveId(categoryId)) {
            return;
        }

        if (!ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
            this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
            return;
        }

        CfhTopic topic = Emulator.getGameEnvironment().getModToolManager().getCfhTopic(categoryId);

        if (topic == null) {
            this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
            return;
        }

        ModToolDefaultSanction sanction = ModToolDefaultSanction.of(topic, userId);
        if (ModToolPermissions.refusesAction(this.client, ModToolPermissions.permissionFor(sanction.type()), userId))
            return;

        String reason = ModToolInputGuard.isSafeMessage(message) ? message : "";

        if (!sanction.apply(this.client.getUser(), userId, topic.id, reason)) {
            ModToolSanctionAlertEvent.tellNotApplied(this.client, userId);
            return;
        }

        ModToolTicketSanctionLog.log(this.client.getUser(), issueId, sanction.type(), userId, topic.id);
        this.client.sendResponse(new ModeratorActionResultComposer(userId, true));
    }
}
