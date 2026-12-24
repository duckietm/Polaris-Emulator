package polaris.hotel.guilds.invitations;

import java.util.Comparator;
import java.util.List;

/** The orders the groups overview offers for the user's own lists (groups.sort.* in the client's texts). */
public final class GroupListOrder {
    public static final int UNSORTED = -1;
    public static final int NAME_ASCENDING = 0;
    public static final int NAME_DESCENDING = 1;
    public static final int OLDEST_JOIN = 2;
    public static final int NEWEST_JOIN = 3;
    public static final int MOST_MEMBERS = 4;
    public static final int FEWEST_MEMBERS = 5;

    private static final Comparator<Row> BY_NAME =
            Comparator.comparing(row -> row.entry().summary().name(), String.CASE_INSENSITIVE_ORDER);
    private static final Comparator<Row> BY_JOIN = Comparator.comparingInt(Row::since);
    private static final Comparator<Row> BY_MEMBERS =
            Comparator.comparingInt(row -> row.entry().summary().memberCount());

    /** A row of the list and when the user joined its group. */
    record Row(GroupListEntry entry, int since) {}

    private GroupListOrder() {}

    /** Sorts in place; equal rows and an unknown order keep the order they came in. */
    static void sort(List<Row> rows, int order) {
        switch (order) {
            case NAME_ASCENDING -> rows.sort(BY_NAME);
            case NAME_DESCENDING -> rows.sort(BY_NAME.reversed());
            case OLDEST_JOIN -> rows.sort(BY_JOIN);
            case NEWEST_JOIN -> rows.sort(BY_JOIN.reversed());
            case MOST_MEMBERS -> rows.sort(BY_MEMBERS.reversed());
            case FEWEST_MEMBERS -> rows.sort(BY_MEMBERS);
            default -> {}
        }
    }
}
