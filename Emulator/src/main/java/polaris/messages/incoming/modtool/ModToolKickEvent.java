package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

public class ModToolKickEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            ScripterManager.scripterDetected(
                    this.client,
                    Emulator.getTexts()
                            .getValue("scripter.warning.modtools.kick")
                            .replace(
                                    "%username%",
                                    this.client.getUser().getUserInfo().getUsername()));
            return;
        }

        int userId = this.packet.readInt();
        String message = ModToolInputGuard.normalize(this.packet.readString());
        this.packet.readInt(); // Moderator category; kick auditing currently stores the normalized message.
        int issueId = 0;

        if (this.packet.bytesAvailable() > 0) {
            issueId = this.packet.readInt();
        }

        if (!ModToolTicketGuard.isPositiveId(userId) || !ModToolInputGuard.isSafeMessage(message)) {
            return;
        }

        if (ModToolPermissions.refusesAction(this.client, Permission.ACC_MODTOOL_USER_KICK, userId)) return;

        User target = Emulator.getGameEnvironment().getUserManager().getUser(userId);

        if (target == null) {
            ModToolSanctionAlertEvent.tellNotApplied(this.client, userId);
            return;
        }

        if (target.hasPermission(Permission.ACC_UNKICKABLE)
                || !ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
            this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
            return;
        }

        Emulator.getGameEnvironment().getModToolManager().kick(this.client.getUser(), target, message);
        ModToolTicketSanctionLog.log(this.client.getUser(), issueId, "KICK", userId, 0);
        this.client.sendResponse(new ModeratorActionResultComposer(userId, true));
    }
}
