package polaris.hotel.guilds.invitations;

import java.sql.SQLException;
import java.util.List;

/** Where group invitations, the invitation setting and the few group facts the invitations need are kept. */
public interface GroupInvitationStore {
    /** At most this many real memberships per user, as joining a group allows. */
    int MAX_MEMBERSHIPS = 100;
    /** At most this many members per group, as joining a group allows. */
    int MAX_MEMBERS = 50_000;

    /**
     * The result of an invite: {@link GroupInvitationResults#OK} with the new invitation, {@link
     * GroupInvitationResults#ALREADY_INVITED} with the pending one (refreshed: inviter, room and time are the new
     * ones), or a refusal without one.
     */
    record Created(int code, GroupInvitation invitation) {}

    /** The result of an accept; {@code wasRequest} when a pending join request became the membership. */
    record Accepted(int code, boolean wasRequest) {}

    /** An invitation of a group with the invited user's name and figure, for the guild members window. */
    record InvitedMember(GroupInvitation invitation, String username, String look) {}

    /** A group the user is in, their level there (owner 0, admin 1, member 2) and when they joined. */
    record Membership(int guildId, int level, int since) {}

    /** A group of the trending or newest list and its number (new members, or creation time). */
    record Ranked(int guildId, int score) {}

    Created create(int guildId, int userId, int inviterId, int roomId, int now) throws SQLException;

    /**
     * Joins the invitation's user to its group as a member, in one transaction that checks the invitation is still
     * there and theirs, that they are not in the group yet and that neither limit is reached.
     */
    Accepted accept(int invitationId, int userId, int now) throws SQLException;

    GroupInvitation find(int invitationId) throws SQLException;

    /** Deletes the invitation; the row that went, or null when it was already gone. */
    GroupInvitation delete(int invitationId) throws SQLException;

    /** Deletes the user's invitation to the group; the row that went, or null. */
    GroupInvitation deleteFor(int guildId, int userId) throws SQLException;

    /** Deletes all of the user's invitations; the rows that went. */
    List<GroupInvitation> deleteAllFor(int userId) throws SQLException;

    /** The user's pending invitations, newest first. */
    List<GroupInvitation> forUser(int userId) throws SQLException;

    /** The group's pending invitations. */
    List<GroupInvitation> forGuild(int guildId) throws SQLException;

    List<InvitedMember> invitedMembers(int guildId, String query, int offset, int limit) throws SQLException;

    int countInvitedMembers(int guildId, String query) throws SQLException;

    int count(int userId) throws SQLException;

    /** Who may invite the user: 0 friends, 1 friends with a relationship status, 2 nobody. */
    int inviteMode(int userId) throws SQLException;

    void saveInviteMode(int userId, int mode) throws SQLException;

    /** The relationship status the user gave the friend, or -1 when they are not friends. */
    int relation(int userId, int friendId) throws SQLException;

    /** Whether either user blocked the other. */
    boolean blockedEitherWay(int userId, int otherId) throws SQLException;

    /** The groups the user is in (not requests, not blocks). */
    List<Membership> memberships(int userId) throws SQLException;

    /** Groups by members that joined since {@code since}, most first; {@code query} filters by name. */
    List<Ranked> trending(String query, int since, int offset, int limit) throws SQLException;

    int countTrending(String query, int since) throws SQLException;

    /** Groups by creation, newest first; {@code query} filters by name. */
    List<Ranked> newest(String query, int offset, int limit) throws SQLException;

    int countNewest(String query) throws SQLException;
}
