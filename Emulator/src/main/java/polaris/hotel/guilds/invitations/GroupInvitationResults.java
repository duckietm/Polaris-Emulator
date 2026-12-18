package polaris.hotel.guilds.invitations;

/**
 * The result codes of the group invitation packets (AIR {@code groups.result.N} and
 * {@code groups.invite_friends.result.N}). 15 and 16 exist only for the invitation sent result.
 */
public final class GroupInvitationResults {
    public static final int OK = 0;
    public static final int INVITATION_GONE = 1;
    public static final int GROUP_GONE = 2;
    public static final int NO_PERMISSION = 3;
    public static final int GROUP_FULL = 4;
    public static final int MEMBERSHIP_LIMIT = 5;
    public static final int MEMBERSHIP_LEVEL = 6;
    public static final int INVALID_REQUEST = 7;
    public static final int TRY_AGAIN = 8;
    public static final int ALREADY_MEMBER = 9;
    public static final int NOT_IN_THIS_ROOM = 10;
    public static final int SETTINGS_REFUSE = 11;
    public static final int ALREADY_INVITED = 12;
    public static final int FRIENDS_ONLY = 13;
    public static final int TOO_MANY = 14;
    public static final int BLOCKED = 15;
    public static final int OWNER_ONLY = 16;

    private GroupInvitationResults() {}
}
