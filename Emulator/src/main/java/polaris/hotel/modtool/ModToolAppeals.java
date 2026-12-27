package polaris.hotel.modtool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;

/**
 * An appealed report goes back to the moderators' open reports, and closing it there answers the appeal: closed as
 * handled means something was done after all, closed as useless or abusive means the first decision stands.
 */
public final class ModToolAppeals {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModToolAppeals.class);

    /** What the moderators read before the text of a report that came back. */
    static final String MARK = "[Appeal] ";

    private ModToolAppeals() {}

    /** Puts the report the reporter just appealed back in the list every moderator on duty sees. */
    public static void reopen(int ticketId) {
        ModToolIssue issue = load(ticketId);

        if (issue == null || !isPending(issue)) return;

        ModToolManager modTools = WiredPlatform.gameEnvironment().getModToolManager();
        modTools.addTicket(issue);
        modTools.updateTicketToMods(issue);
    }

    static boolean isPending(ModToolIssue issue) {
        return issue.appealState == MyReportStatus.APPEAL_PENDING;
    }

    /** An appeal filed on a report that is still closed: the report is nobody's again. */
    static ModToolIssue restore(ModToolIssue issue) {
        if (isPending(issue) && issue.state == ModToolTicketState.CLOSED) {
            issue.state = ModToolTicketState.OPEN;
            issue.modId = -1;
            issue.modName = "";
        }

        return issue;
    }

    /** Called when a report is closed, after its outcome is known. A report without an appeal is left alone. */
    static void settle(ModToolIssue issue) {
        if (!isPending(issue)) return;

        issue.appealState = issue.sanctioned ? MyReportStatus.APPEAL_ACTION : MyReportStatus.APPEAL_NO_ACTION;
        issue.appealResolvedTimestamp = issue.closedTimestamp;
    }

    static String messageOf(ModToolIssue issue) {
        String message = issue.message == null ? "" : issue.message;
        return isPending(issue) ? MARK + message : message;
    }

    private static ModToolIssue load(int ticketId) {
        try (Connection connection = WiredPlatform.database().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement(ModToolManager.SELECT_TICKETS + "WHERE support_tickets.id = ?")) {
            statement.setInt(1, ticketId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? restore(new ModToolIssue(set)) : null;
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return null;
        }
    }
}
