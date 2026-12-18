package polaris.messages.outgoing.guilds;

import java.util.List;
import polaris.hotel.guilds.invitations.GroupListEntry;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Groups overview list (AIR 3388, sent as 9501): {@code int requestId, int resultCode, int listType, int chunkIndex,
 * int chunkSize, string query, int total, int n}, then per entry a GroupSummary and by list type: 3 invitations
 * {@code int invitationId, int inviterId, string inviterName}, 4 trending {@code int trendingScore}, 5 newest
 * {@code string creationDate}.
 */
public class GroupListResultComposer extends MessageComposer {
    private final int requestId;
    private final int resultCode;
    private final int listType;
    private final int chunkIndex;
    private final int chunkSize;
    private final String query;
    private final int total;
    private final List<GroupListEntry> entries;

    public GroupListResultComposer(
            int requestId,
            int resultCode,
            int listType,
            int chunkIndex,
            int chunkSize,
            String query,
            int total,
            List<GroupListEntry> entries) {
        this.requestId = requestId;
        this.resultCode = resultCode;
        this.listType = listType;
        this.chunkIndex = chunkIndex;
        this.chunkSize = chunkSize;
        this.query = query == null ? "" : query;
        this.total = total;
        this.entries = List.copyOf(entries);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GroupListResultComposer);
        this.response.appendInt(this.requestId);
        this.response.appendInt(this.resultCode);
        this.response.appendInt(this.listType);
        this.response.appendInt(this.chunkIndex);
        this.response.appendInt(this.chunkSize);
        this.response.appendString(this.query);
        this.response.appendInt(this.total);
        this.response.appendInt(this.entries.size());
        for (GroupListEntry entry : this.entries) {
            entry.summary().serialize(this.response);
            switch (this.listType) {
                case GroupListEntry.LIST_INVITATIONS -> {
                    this.response.appendInt(entry.invitationId());
                    this.response.appendInt(entry.inviterId());
                    this.response.appendString(entry.inviterName());
                }
                case GroupListEntry.LIST_TRENDING -> this.response.appendInt(entry.trendingScore());
                case GroupListEntry.LIST_NEWEST -> this.response.appendString(entry.creationDate());
                default -> {}
            }
        }
        return this.response;
    }
}
