package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.hotel.guilds.invitations.RoomGroupRoles;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectInviteToGroup;
import polaris.hotel.items.interactions.wiredofficial.WiredEffectRemoveFromGroup;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.outgoing.generic.alerts.UpdateFailedComposer;
import polaris.messages.outgoing.guilds.GuildFavoriteRoomUserUpdateComposer;
import polaris.messages.outgoing.guilds.GuildInfoComposer;
import polaris.plugin.PluginManager;
import polaris.plugin.events.guilds.GuildRemovedMemberEvent;

/**
 * Group membership for the official group boxes: the groups a box may use (those its owner owns), the group
 * membership trigger's event and the remove-from-group action. The invite action ({@code wf_act_invite_group}) hands
 * its users to the group invitations ({@link GroupInvitationManager}).
 */
public final class WiredGroupMembership {
    public static final String GROUP_NOT_OWNED = "wiredfurni.error.group_not_owned";
    /** Runtime error key (without {@code room.error.wired.}) of too many invitations in one run. */
    public static final String INVITATION_LIMIT_ERROR = "group_invitation_limit";
    /** Only the box's owner reads and changes a group box: it acts on that owner's groups. */
    public static final String OWNER_ONLY = "wiredfurni.error.owner_only";
    /** Whether the invite action can invite: Polaris has group invitations. */
    public static final boolean INVITE_SUPPORTED = true;

    public static final int CHANGE_JOINED = 0;
    public static final int CHANGE_LEFT = 1;

    /** The text of the membership trigger's custom event: prefix, group id, ':', change. */
    static final String EVENT_PREFIX = "group_membership:";

    private WiredGroupMembership() {}

    /** The groups the box's owner owns, by id (wired context entry 9). */
    public static List<Guild> ownedGroups(int ownerId) {
        GuildManager manager = manager();
        if (manager == null || ownerId <= 0) return List.of();
        List<Guild> owned = new ArrayList<>(manager.getOwnedGuilds(ownerId));
        owned.removeIf(guild -> guild == null || guild.getOwnerId() != ownerId);
        owned.sort(Comparator.comparingInt(Guild::getId));
        return owned;
    }

    /** Whether the user owns the group. */
    public static boolean owns(int userId, int guildId) {
        if (guildId <= 0 || userId <= 0) return false;
        GuildManager manager = manager();
        Guild guild = manager != null ? manager.getGuild(guildId) : null;
        return guild != null && guild.getOwnerId() == userId;
    }

    /**
     * Whether a box may act on its group now: its owner still owns it. A box saved before group boxes were their
     * owner's alone may hold a group of the room's owner, which keeps working.
     */
    public static boolean usable(Room room, UserItem box, int guildId) {
        return owns(box.getUserId(), guildId) || (room != null && owns(room.getOwnerId(), guildId));
    }

    /** Whether the furni is a group box of somebody else; the user is then told it is closed to them. */
    public static boolean refuses(UserItem box, User user) {
        if (!(box instanceof WiredEffectInviteToGroup || box instanceof WiredEffectRemoveFromGroup)) return false;
        if (user == null || user.getUserInfo() == null || user.getUserInfo().getId() == box.getUserId()) return false;
        if (user.getClient() != null) user.getClient().sendResponse(new UpdateFailedComposer(OWNER_ONLY));
        return true;
    }

    /**
     * Tells the membership triggers of the user's room that the user joined or left the group, and the room their new
     * group role.
     */
    public static void fire(User user, int guildId, int change) {
        if (user == null || guildId <= 0 || user.getUserInfo() == null) return;
        Room room = user.getUserInfo().getCurrentRoom();
        if (room == null || user.getRoomUnit() == null) return;
        RoomGroupRoles.refresh(user, guildId);
        WiredManager.handleEvent(WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                .actor(user.getRoomUnit())
                .text(eventText(guildId, change))
                .build());
    }

    /** {@link #fire(User, int, int)} for a user id; nothing when the user is offline. */
    public static void fire(int userId, int guildId, int change) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        if (environment == null || environment.getUserManager() == null) return;
        fire(environment.getUserManager().getUser(userId), guildId, change);
    }

    static String eventText(int guildId, int change) {
        return EVENT_PREFIX + guildId + ":" + change;
    }

    /** Whether the event is a membership change of the group to {@code change}. */
    public static boolean matches(WiredEvent event, int guildId, int change) {
        if (event == null || event.getType() != WiredEvent.Type.CUSTOM || guildId <= 0) return false;
        return eventText(guildId, change).equals(event.getText().orElse(null));
    }

    /**
     * Takes the user out of the group as leaving does (the owner stays); with {@code cancelInvitation} the user's
     * pending invitation to the group is cancelled too (AIR "Cancel the group invitation if it exists"). A pending
     * join request is not an invitation and stays. Returns whether a membership or an invitation went.
     */
    public static boolean remove(Guild guild, User user, boolean cancelInvitation) {
        GuildManager manager = manager();
        if (guild == null || user == null || user.getUserInfo() == null || manager == null) return false;
        int userId = user.getUserInfo().getId();
        if (guild.getOwnerId() == userId) return false;
        boolean cancelled = false;
        if (cancelInvitation) {
            GroupInvitationManager invitations = GroupInvitationManager.current();
            cancelled = invitations != null && invitations.cancelFor(guild.getId(), userId);
        }
        GuildMember member = manager.getGuildMember(guild.getId(), userId);
        if (member == null
                || member.getRank() == null
                || member.getRank() == GuildRank.DELETED
                || member.getRank() == GuildRank.REQUESTED) {
            return cancelled;
        }

        PluginManager plugins = WiredPlatform.pluginManager();
        if (plugins != null) {
            GuildRemovedMemberEvent event = plugins.fireEvent(new GuildRemovedMemberEvent(guild, userId, user));
            if (event != null && event.isCancelled()) return false;
        }

        boolean wasFavourite = user.getUserStats().guild == guild.getId();
        if (!manager.removeMemberRow(guild, userId)) return false;
        guild.decreaseMemberCount();
        user.getUserStats().removeGuild(guild.getId());
        if (user.getUserStats().guild == guild.getId()) user.getUserStats().guild = 0;

        Room current = user.getUserInfo().getCurrentRoom();
        if (current != null && user.getRoomUnit() != null) {
            if (wasFavourite) {
                current.sendComposer(new GuildFavoriteRoomUserUpdateComposer(user.getRoomUnit(), null).compose());
            }
            if (current.getId() == guild.getRoomId()) current.refreshRightsForUser(user);
        }
        if (user.getClient() != null)
            user.getClient().sendResponse(new GuildInfoComposer(guild, user.getClient(), false, null));

        GameEnvironment environment = WiredPlatform.gameEnvironment();
        Room guildRoom = environment != null && environment.getRoomManager() != null
                ? environment.getRoomManager().getRoom(guild.getRoomId())
                : null;
        if (guildRoom != null && guildRoom.getGuildId() == guild.getId()) guildRoom.ejectUserFurni(userId);

        fire(user, guild.getId(), CHANGE_LEFT);
        return true;
    }

    private static GuildManager manager() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null ? environment.getGuildManager() : null;
    }
}
