package polaris.messages.incoming.modtool;

import java.util.LinkedHashSet;
import java.util.Set;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.modtool.CfhTopic;
import polaris.hotel.modtool.ModToolDefaultSanction;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolManager;
import polaris.hotel.modtool.ModToolPermissions;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.ModeratorActionResultComposer;

/** "Close with default action": gives the reported user the previewed sanction and closes the window's reports. */
public class ModToolIssueDefaultSanctionEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 2000;
    }

    @Override
    public void handle() throws Exception {
        if (this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)) {
            GameEnvironment environment = Emulator.getGameEnvironment();
            int issueId = this.packet.readInt();
            int groupedCount = this.packet.readInt();

            if (!ModToolTicketGuard.isValidIdListSize(groupedCount)) {
                return;
            }

            Set<Integer> issueIds = new LinkedHashSet<>();

            for (int i = 0; i < groupedCount; i++) {
                issueIds.add(this.packet.readInt());
            }

            int category = this.packet.readInt();

            if (!ModToolTicketGuard.isPositiveId(issueId)) {
                return;
            }

            ModToolManager modTools = environment.getModToolManager();
            ModToolIssue primary = modTools.getTicket(issueId);

            if (primary == null) {
                return;
            }

            if (!ModToolTicketGuard.isOwnedBy(primary, this.client.getUser())) {
                this.client.getUser().alert(Emulator.getTexts().getValue("supporttools.not_ticket_owner"));
                return;
            }

            if (!ModToolManager.canModerateTarget(this.client.getUser(), primary.reportedId)) {
                this.client.sendResponse(new ModeratorActionResultComposer(primary.reportedId, false));
                return;
            }

            CfhTopic topic =
                    modTools.getCfhTopic(ModToolTicketGuard.isPositiveId(category) ? category : primary.category);
            int topicId = topic == null ? 0 : topic.id;
            ModToolDefaultSanction sanction = ModToolDefaultSanction.of(topic, primary.reportedId);

            if (ModToolPermissions.refusesAction(
                    this.client, ModToolPermissions.permissionFor(sanction.type()), primary.reportedId)) return;

            if (!sanction.apply(this.client.getUser(), primary.reportedId, topicId, "")) {
                ModToolSanctionAlertEvent.tellNotApplied(this.client, primary.reportedId);
                return;
            }

            ModToolTicketSanctionLog.log(this.client.getUser(), issueId, sanction.type(), primary.reportedId, topicId);
            this.client.sendResponse(new ModeratorActionResultComposer(primary.reportedId, true));
            issueIds.add(issueId);

            for (int id : issueIds) {
                ModToolIssue issue = modTools.getTicket(id);

                if (!ModToolTicketGuard.isOwnedBy(issue, this.client.getUser())) continue;

                User sender = environment.getUserManager().getUser(issue.senderId);
                modTools.closeTicketAsHandled(issue, sender);
            }
        }
    }
}
