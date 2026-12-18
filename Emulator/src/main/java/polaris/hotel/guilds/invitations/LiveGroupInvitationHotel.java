package polaris.hotel.guilds.invitations;

import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.messages.outgoing.guilds.GuildInfoComposer;
import polaris.plugin.PluginManager;
import polaris.plugin.events.guilds.GuildUserJoinEvent;
import polaris.threading.ThreadPooling;

/** {@link GroupInvitationManager.Hotel} on the running hotel. */
final class LiveGroupInvitationHotel implements GroupInvitationManager.Hotel {

    private static GuildManager guilds() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null ? environment.getGuildManager() : null;
    }

    @Override
    public User onlineUser(int userId) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null && environment.getUserManager() != null
                ? environment.getUserManager().getUser(userId)
                : null;
    }

    @Override
    public Guild guild(int guildId) {
        GuildManager manager = guilds();
        return manager != null && guildId > 0 ? manager.getGuild(guildId) : null;
    }

    @Override
    public GuildMember member(int guildId, int userId) {
        GuildManager manager = guilds();
        return manager != null ? manager.getGuildMember(guildId, userId) : null;
    }

    @Override
    public int now() {
        return WiredPlatform.unixTimestamp();
    }

    @Override
    public long nanos() {
        return System.nanoTime();
    }

    @Override
    public void async(Runnable task) {
        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) threading.run(task);
        else task.run();
    }

    @Override
    public boolean mayJoin(Guild guild, User user) {
        PluginManager plugins = WiredPlatform.pluginManager();
        if (plugins == null) return true;
        GuildUserJoinEvent event = plugins.fireEvent(
                new GuildUserJoinEvent(guild, user.getUserInfo().getId(), user));
        return event == null || !event.isCancelled();
    }

    @Override
    public void joined(Guild guild, User user) {
        WiredGroupMembership.fire(user, guild.getId(), WiredGroupMembership.CHANGE_JOINED);
        if (user.getClient() != null) {
            user.getClient()
                    .sendResponse(new GuildInfoComposer(
                            guild,
                            user.getClient(),
                            false,
                            this.member(guild.getId(), user.getUserInfo().getId())));
        }
        Room room = user.getUserInfo().getCurrentRoom();
        if (room != null && room.getGuildId() == guild.getId()) room.refreshRightsForUser(user);
    }
}
