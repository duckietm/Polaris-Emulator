package polaris.messages.incoming.modtool;

import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ModToolPickedSanction;
import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

/** The "Trade lock" of the mod action window, online or not, for the length that was picked. */
public class ModToolSanctionTradeLockEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        int userId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());
        int durationSeconds = this.packet.readInt();
        int cfhTopic = this.packet.readInt();
        int issueId = 0;

        if (this.packet.bytesAvailable() > 0) {
            issueId = this.packet.readInt();
        }

        if (!ModToolTicketGuard.isPositiveId(userId)
                || !ModToolTicketGuard.isPositiveId(cfhTopic)
                || !ModToolInputGuard.isSafeMessage(message)
                || durationSeconds <= 0) {
            return;
        }

        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) return;
        if (ModToolPermissions.refusesAction(this.client, Permission.ACC_MODTOOL_USER_ALERT, userId)) return;

        boolean locked = ModToolManager.canModerateTarget(this.client.getUser(), userId)
                && ModToolPickedSanction.tradeLock(this.client.getUser(), userId, message, durationSeconds);

        if (locked) {
            ModToolTicketSanctionLog.log(this.client.getUser(), issueId, "TRADE_LOCK", userId, cfhTopic);
        }

        this.client.sendResponse(new ModeratorActionResultComposer(userId, locked));
    }
}
