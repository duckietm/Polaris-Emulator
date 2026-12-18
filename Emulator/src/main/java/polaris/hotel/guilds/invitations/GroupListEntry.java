package polaris.hotel.guilds.invitations;

/** A row of the groups overview: the group and what its list adds (invitation, trending score or creation date). */
public record GroupListEntry(
        GroupSummary summary,
        int invitationId,
        int inviterId,
        String inviterName,
        int trendingScore,
        String creationDate) {
    public static final int LIST_ALL = 0;
    public static final int LIST_OWNED = 1;
    public static final int LIST_ADMINISTRATED = 2;
    public static final int LIST_INVITATIONS = 3;
    public static final int LIST_TRENDING = 4;
    public static final int LIST_NEWEST = 5;

    public GroupListEntry {
        inviterName = inviterName == null ? "" : inviterName;
        creationDate = creationDate == null ? "" : creationDate;
    }

    public static GroupListEntry of(GroupSummary summary) {
        return new GroupListEntry(summary, 0, 0, "", 0, "");
    }
}
