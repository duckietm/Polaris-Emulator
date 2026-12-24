package polaris.hotel.guilds;

import polaris.hotel.GameEnvironment;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.guilds.GroupDetailsChangedComposer;

/**
 * Tells whoever may be looking at a group that its name, badge, colours or settings changed, so an open group window
 * asks for the group again: its online members and the users in its home room, each once.
 */
public final class GuildDetailsNotice {
    private GuildDetailsNotice() {}

    public static void send(GameEnvironment environment, Guild guild) {
        ServerMessage message = new GroupDetailsChangedComposer(guild.getId()).compose();
        for (User user : environment.getUserManager().getOnlineUsers().values()) {
            if (user == null || user.getClient() == null || !concerns(user, guild)) continue;
            user.getClient().sendResponse(message);
        }
    }

    private static boolean concerns(User user, Guild guild) {
        if (user.getUserStats() != null && user.getUserStats().hasGuild(guild.getId())) return true;
        Room room = user.getUserInfo() != null ? user.getUserInfo().getCurrentRoom() : null;
        return room != null && room.getId() == guild.getRoomId();
    }
}
