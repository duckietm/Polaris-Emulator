package polaris.hotel.guilds.invitations;

import polaris.hotel.guilds.Guild;
import polaris.messages.ServerMessage;

/**
 * AIR's group summary of the groups overview, the invitation popup and the invitation results: {@code int groupId,
 * string name, string description, string badgeCode, int memberCount, int role, int homeRoomId}. The role is the
 * viewer's: {@link #ROLE_NONE}, {@link #ROLE_MEMBER}, {@link #ROLE_ADMIN} or {@link #ROLE_OWNER}.
 */
public record GroupSummary(
        int groupId, String name, String description, String badgeCode, int memberCount, int role, int homeRoomId) {
    public static final int ROLE_NONE = 0;
    public static final int ROLE_MEMBER = 1;
    public static final int ROLE_ADMIN = 2;
    public static final int ROLE_OWNER = 3;

    public GroupSummary {
        name = name == null ? "" : name;
        description = description == null ? "" : description;
        badgeCode = badgeCode == null ? "" : badgeCode;
    }

    public static GroupSummary of(Guild guild, int role) {
        return new GroupSummary(
                guild.getId(),
                guild.getName(),
                guild.getDescription(),
                guild.getBadge(),
                guild.getMemberCount(),
                role,
                guild.getRoomId());
    }

    public void serialize(ServerMessage message) {
        message.appendInt(this.groupId);
        message.appendString(this.name);
        message.appendString(this.description);
        message.appendString(this.badgeCode);
        message.appendInt(this.memberCount);
        message.appendInt(this.role);
        message.appendInt(this.homeRoomId);
    }
}
