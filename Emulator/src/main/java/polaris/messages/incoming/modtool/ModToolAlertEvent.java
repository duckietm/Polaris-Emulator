package polaris.messages.incoming.modtool;

import polaris.Emulator;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.modtool.ScripterManager;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModToolIssueResponseAlertComposer;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;
import polaris.plugin.events.support.SupportUserAlertedReason;

public class ModToolAlertEvent extends MessageHandler {
    /** The hotel's users, for the moderation handlers of this package. */
    static UserManager users() {
        return Emulator.getGameEnvironment().getUserManager();
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            int userId = this.packet.readInt();
            String message = ModToolInputGuard.normalize(this.packet.readString());

            if (!ModToolTicketGuard.isPositiveId(userId) || !ModToolInputGuard.isSafeMessage(message)) {
                return;
            }

            if (ModToolPermissions.refusesAction(this.client, Permission.ACC_MODTOOL_USER_ALERT, userId)) return;

            User alertedUser = users().getUser(userId);

            if (alertedUser == null) {
                ModToolSanctionAlertEvent.tellNotApplied(this.client, userId);
                return;
            }

            // Writing to somebody whose report you are holding is answering that report: the client
            // shows it under the call for help, not as a warning out of nowhere.
            if (Emulator.getGameEnvironment()
                            .getModToolManager()
                            .pickedTicketOf(
                                    this.client.getUser().getUserInfo().getId(),
                                    alertedUser.getUserInfo().getId())
                    != null) {
                alertedUser.getClient().sendResponse(new ModToolIssueResponseAlertComposer(message));
                return;
            }

            if (!ModToolManager.canModerateTarget(this.client.getUser(), userId)) {
                this.client.sendResponse(new ModeratorActionResultComposer(userId, false));
                return;
            }

            Emulator.getGameEnvironment()
                    .getModToolManager()
                    .alert(this.client.getUser(), alertedUser, message, SupportUserAlertedReason.ALERT);
        } else {
            ScripterManager.scripterDetected(
                    this.client,
                    Emulator.getTexts()
                            .getValue("scripter.warning.modtools.kick")
                            .replace(
                                    "%username%",
                                    this.client.getUser().getUserInfo().getUsername()));
        }
    }
}
