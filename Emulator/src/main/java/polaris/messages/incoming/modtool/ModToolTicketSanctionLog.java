package polaris.messages.incoming.modtool;

import polaris.hotel.modtool.HousekeepingAuditLog;
import polaris.hotel.users.User;

/** Keeps which report a sanction was given for: the staff log says who sanctioned whom, how, and for which report. */
final class ModToolTicketSanctionLog {
    static final String ACTION = "modtool.sanction";

    private ModToolTicketSanctionLog() {}

    /** Logs a sanction started from report {@code issueId}; without a report there is nothing to keep. */
    static void log(User moderator, int issueId, String type, int userId, int topicId) {
        if (!ModToolTicketGuard.isPositiveId(issueId)) return;

        HousekeepingAuditLog.log(
                moderator.getUserInfo().getId(),
                moderator.getUserInfo().getUsername(),
                ACTION,
                userId,
                "type=" + type + " issue=" + issueId + " topic=" + topicId,
                moderator.getUserInfo().getIpLogin());
    }
}
