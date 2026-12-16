package polaris.messages.incoming.guilds.forums;

import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.forums.ForumThread;
import polaris.hotel.guilds.forums.ForumThreadState;
import polaris.hotel.permissions.Permission;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.guilds.forums.ThreadUpdatedMessageComposer;

/**
 * AIR GetThread (3900): one thread of a forum, as a "groupforum/&lt;group&gt;/&lt;thread&gt;" link opens it. The client
 * waits for the thread (UpdateThread) before it asks for the messages; without this handler the link did nothing.
 * Read rights and hidden threads as GuildForumThreadsMessagesEvent; a refused or unknown thread gets no answer.
 */
public class GuildForumGetThreadEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int guildId = this.packet.readInt();
        int threadId = this.packet.readInt();

        if (!GuildForumInputGuard.isPositiveId(guildId) || !GuildForumInputGuard.isPositiveId(threadId)) return;

        Guild guild = GuildForumThreadsMessagesEvent.guilds().getGuild(guildId);
        ForumThread thread = ForumThread.getById(threadId);
        if (guild == null || thread == null || !guild.hasForum() || thread.getGuildId() != guildId) return;

        int userId = this.client.getUser().getUserInfo().getId();
        boolean hasStaffPermissions = this.client.getUser().hasPermission(Permission.ACC_MODTOOL_TICKET_Q);
        GuildMember member = GuildForumThreadsMessagesEvent.guilds().getGuildMember(guildId, userId);
        boolean isGuildAdministrator = guild.getOwnerId() == userId
                || (member != null && member.getRank().equals(GuildRank.ADMIN));

        if (!guild.canUserReadForum(userId, member, hasStaffPermissions)) return;
        if (!ForumThreadState.visibleTo(thread.getState(), hasStaffPermissions, isGuildAdministrator)) return;

        this.client.sendResponse(new ThreadUpdatedMessageComposer(
                guild, thread, this.client.getUser(), thread.isPinned(), thread.isLocked()));
    }
}
