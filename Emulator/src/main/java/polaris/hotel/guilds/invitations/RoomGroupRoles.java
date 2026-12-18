package polaris.hotel.guilds.invitations;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntFunction;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.users.RoomUserStatusComposer;

/**
 * AIR's {@code roomGroupRole} of a user in the room users packet: their place in the group of the room they are in.
 * The avatar menu offers "Invite to group" when the viewer is the owner or an admin and the target is not in the
 * group. The client does not name the values: Polaris sends {@link #NONE} (not a member, or no group room), {@link
 * #ADMIN}, {@link #OWNER} and {@link #MEMBER}. Sent with the user, and again with their status when it changes while they are in the group's room
 * ({@link #refresh}).
 */
public final class RoomGroupRoles {
    public static final int NONE = 0;
    public static final int ADMIN = 1;
    public static final int OWNER = 2;
    public static final int MEMBER = 3;

    private final IntFunction<Guild> guilds;
    private final Function<Guild, Set<Integer>> admins;

    RoomGroupRoles(IntFunction<Guild> guilds, Function<Guild, Set<Integer>> admins) {
        this.guilds = Objects.requireNonNull(guilds, "guilds");
        this.admins = Objects.requireNonNull(admins, "admins");
    }

    /** The roles of the users, in their order, on the running hotel. */
    public static int[] of(List<User> users) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        GuildManager manager = environment != null ? environment.getGuildManager() : null;
        if (manager == null) return new int[users.size()];
        return new RoomGroupRoles(
                        manager::getGuild, guild -> manager.getOnlyAdmins(guild).keySet())
                .roles(users);
    }

    /**
     * Sends the user's new role to the room they are in when that room belongs to the group: after joining or
     * leaving it, or gaining or losing admin rights.
     */
    public static void refresh(User user, int guildId) {
        if (user == null || guildId <= 0 || user.getUserInfo() == null || user.getRoomUnit() == null) return;
        Room room = user.getUserInfo().getCurrentRoom();
        if (room == null || room.getGuildId() != guildId) return;
        room.sendComposer(RoomUserStatusComposer.withGroupRoles(user).compose());
    }

    int[] roles(List<User> users) {
        int[] roles = new int[users.size()];
        Map<Integer, Set<Integer>> adminsByGuild = new HashMap<>();
        for (int index = 0; index < users.size(); index++) {
            roles[index] = this.role(users.get(index), adminsByGuild);
        }
        return roles;
    }

    private int role(User user, Map<Integer, Set<Integer>> adminsByGuild) {
        if (user == null || user.getUserInfo() == null) return NONE;
        Room room = user.getUserInfo().getCurrentRoom();
        int guildId = room != null ? room.getGuildId() : 0;
        if (guildId <= 0) return NONE;
        Guild guild = this.guilds.apply(guildId);
        if (guild == null) return NONE;
        int userId = user.getUserInfo().getId();
        if (guild.getOwnerId() == userId) return OWNER;
        if (user.getUserStats() == null || !user.getUserStats().hasGuild(guildId)) return NONE;
        Set<Integer> admins = adminsByGuild.computeIfAbsent(guildId, _ -> this.admins.apply(guild));
        return admins != null && admins.contains(userId) ? ADMIN : MEMBER;
    }
}
