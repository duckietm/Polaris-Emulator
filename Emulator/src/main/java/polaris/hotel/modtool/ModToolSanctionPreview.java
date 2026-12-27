package polaris.hotel.modtool;

import polaris.Emulator;
import polaris.messages.outgoing.modtool.CfhSanctionComposer;

/**
 * Builds the {@code CfhSanctionComposer} (2782, official
 * {@code SanctionStatusMessageEvent} payload read by
 * {@code IssueManager.updateSanctionData}) that answers the client's
 * {@code requestSanctionData} / {@code requestSanctionDataForAccount}.
 *
 * <p>The official client only displays the sanction the moderator would apply
 * if they closed the ticket with the selected CFH topic, so the preview is
 * what {@link ModToolDefaultSanction} would apply.
 */
public final class ModToolSanctionPreview {
    private ModToolSanctionPreview() {}

    /**
     * @param issueId    the issue the preview belongs to, or -1 for the account variant
     * @param accountId  the account the preview belongs to, or -1 for the issue variant
     * @param categoryId the CFH topic currently selected in the dropdown
     * @param targetId   the user the sanction would hit (the reported user of the issue)
     */
    public static CfhSanctionComposer forTopic(int issueId, int accountId, int categoryId, int targetId) {
        CfhTopic topic = Emulator.getGameEnvironment().getModToolManager().getCfhTopic(categoryId);

        ModToolDefaultSanction sanction = ModToolDefaultSanction.of(topic, targetId);

        return new CfhSanctionComposer(
                issueId,
                accountId,
                new CfhSanctionComposer.CFHSanction(
                        sanction.name(), sanction.hours(), sanction.probationDays(), sanction.isMute(), "", ""));
    }
}
