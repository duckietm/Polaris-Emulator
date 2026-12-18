package polaris.hotel.guilds.invitations;

/**
 * A pending group invitation: its id (the client's invitation id), the group, the invited user, who invited them (0 =
 * WIRED), the room it was made in (0 = not in a room), when (unix seconds) and the inviter's name ("" for WIRED or an
 * inviter that no longer exists).
 */
public record GroupInvitation(
        int id, int guildId, int userId, int inviterId, int roomId, int createdAt, String inviterName) {
    public GroupInvitation {
        inviterName = inviterName == null ? "" : inviterName;
    }
}
