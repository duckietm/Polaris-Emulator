package polaris.messages.outgoing.guilds.forums;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.SettingsState;
import polaris.hotel.guilds.forums.ForumThread;
import polaris.hotel.guilds.forums.ForumThreadComment;
import polaris.hotel.guilds.forums.ForumThreadState;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;
import polaris.messages.outgoing.handshake.ConnectionErrorComposer;

public class GuildForumDataComposer extends MessageComposer {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuildForumDataComposer.class);

    // Cache for user last-seen timestamps: key = "userId:guildId", value = {timestamp, cachedAt}
    private static final ConcurrentHashMap<String, long[]> lastSeenCache = new ConcurrentHashMap<>();
    private static final long LAST_SEEN_CACHE_TTL = 5 * 60 * 1000; // 5 minutes

    // Cache for unread counts: key = "guildId:lastSeenAt", value = {count, cachedAt}
    private static final ConcurrentHashMap<String, long[]> unreadCache = new ConcurrentHashMap<>();
    private static final long UNREAD_CACHE_TTL = 2 * 60 * 1000; // 2 minutes

    static final String UNREAD_SQL = "SELECT COUNT(*) FROM `guilds_forums_comments` "
            + "JOIN `guilds_forums_threads` ON `guilds_forums_threads`.`id` = `guilds_forums_comments`.`thread_id` "
            + "WHERE `guilds_forums_threads`.`guild_id` = ? AND `guilds_forums_comments`.`created_at` > ? "
            + "AND NOT FIND_IN_SET(`guilds_forums_threads`.`state`, ?)";

    public final Guild guild;
    public User user;

    public GuildForumDataComposer(Guild guild, User user) {
        this.guild = guild;
        this.user = user;
    }

    public static void invalidateLastSeenCache(int userId, int guildId) {
        lastSeenCache.remove(userId + ":" + guildId);
    }

    public static void invalidateUnreadCache(int guildId) {
        unreadCache.entrySet().removeIf(entry -> entry.getKey().startsWith(guildId + ":"));
    }

    static int getLastSeenAt(int userId, int guildId) {
        String key = userId + ":" + guildId;
        long now = System.currentTimeMillis();

        long[] cached = lastSeenCache.get(key);
        if (cached != null && (now - cached[1]) < LAST_SEEN_CACHE_TTL) {
            return (int) cached[0];
        }

        int lastSeenAt = 0;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT MAX(`timestamp`) AS `timestamp` FROM `guild_forum_views` WHERE `user_id` = ? AND `guild_id` = ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, guildId);
            ResultSet set = statement.executeQuery();
            if (set.next()) {
                lastSeenAt = set.getInt("timestamp");
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        lastSeenCache.put(key, new long[] {lastSeenAt, now});
        return lastSeenAt;
    }

    private static int getUnreadCount(int guildId, int lastSeenAt, String hiddenStates) {
        String key = guildId + ":" + lastSeenAt + ":" + hiddenStates;
        long now = System.currentTimeMillis();

        long[] cached = unreadCache.get(key);
        if (cached != null && (now - cached[1]) < UNREAD_CACHE_TTL) {
            return (int) cached[0];
        }

        int newComments = 0;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(UNREAD_SQL)) {
            statement.setInt(1, guildId);
            statement.setInt(2, lastSeenAt);
            statement.setString(3, hiddenStates);

            ResultSet set = statement.executeQuery();
            if (set.next()) {
                newComments = set.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        unreadCache.put(key, new long[] {newComments, now});
        return newComments;
    }

    /** The thread states (ForumThreadState) this reader does not see, comma separated. */
    static String hiddenStates(boolean staff, boolean groupAdmin) {
        if (staff) return "";
        return groupAdmin ? "20" : "10,20";
    }

    /**
     * The forum as this user sees it. Threads hidden from the user count for nothing: they used to add pages the thread
     * list then left empty.
     */
    public static void serializeForumData(ServerMessage response, Guild guild, User user) {
        final Set<ForumThread> forumThreads = ForumThread.getByGuildId(guild.getId());
        int userId = user.getUserInfo().getId();
        boolean staff = user.hasPermission(Permission.ACC_MODTOOL_TICKET_Q);
        boolean anyHidden =
                forumThreads.stream().anyMatch(thread -> !ForumThreadState.visibleTo(thread.getState(), false, false));
        boolean groupAdmin = anyHidden && !staff && isGroupAdmin(guild, userId, guilds().getGuildMember(guild, user));

        int totalComments = 0;
        int totalThreads = 0;
        ForumThreadComment lastComment = null;

        for (ForumThread thread : forumThreads) {
            if (!ForumThreadState.visibleTo(thread.getState(), staff, groupAdmin)) continue;

            totalThreads++;
            totalComments += thread.getPostsCount();

            ForumThreadComment comment = thread.getLastComment();
            if (comment != null && (lastComment == null || lastComment.getCreatedAt() < comment.getCreatedAt())) {
                lastComment = comment;
            }
        }

        int newComments = getUnreadCount(
                guild.getId(), getLastSeenAt(userId, guild.getId()), anyHidden ? hiddenStates(staff, groupAdmin) : "");

        writeForumData(response, guild, totalThreads, totalComments, newComments, lastComment);
    }

    private static void writeForumData(
            ServerMessage response,
            Guild guild,
            int totalThreads,
            int totalComments,
            int newComments,
            ForumThreadComment lastComment) {
        response.appendInt(guild.getId());
        response.appendString(guild.getName());
        response.appendString(guild.getDescription());
        response.appendString(guild.getBadge());

        response.appendInt(totalThreads);
        response.appendInt(0); // Rating
        response.appendInt(totalComments); // Total comments
        response.appendInt(newComments); // Unread comments

        response.appendInt(lastComment != null ? lastComment.getCommentId() : -1); // last message id
        response.appendInt(lastComment != null ? lastComment.getUserId() : -1);
        response.appendString(lastComment != null ? ForumThread.authorName(lastComment.getUserId()) : "");
        response.appendInt(lastComment != null ? Emulator.getIntUnixTimestamp() - lastComment.getCreatedAt() : 0);
    }

    private static GuildManager guilds() {
        return Emulator.getGameEnvironment().getGuildManager();
    }

    static boolean isGroupAdmin(Guild guild, int userId, GuildMember member) {
        return guild.getOwnerId() == userId || (member != null && member.getRank().type < GuildRank.MEMBER.type);
    }

    /**
     * Why this reader may not do what a setting allows, as the client's error key, or "" when they may. A request still
     * waiting is no membership: such a user got working buttons whose posts were then refused.
     */
    static String permissionError(SettingsState setting, Guild guild, int userId, GuildMember member, boolean staff) {
        if (staff || guild.getOwnerId() == userId) return "";
        return switch (setting) {
            case EVERYONE -> "";
            case MEMBERS -> member != null && member.getRank().type <= GuildRank.MEMBER.type ? "" : "not_member";
            case ADMINS -> isGroupAdmin(guild, userId, member) ? "" : "not_admin";
            case OWNER -> "not_owner";
        };
    }

    @Override
    protected ServerMessage composeInternal() {

        try {
            this.response.init(Outgoing.GuildForumDataComposer);
            int userId = this.user.getUserInfo().getId();
            GuildMember member = guilds().getGuildMember(guild, user);
            boolean isStaff = this.user.hasPermission(Permission.ACC_MODTOOL_TICKET_Q);
            String errorRead = permissionError(guild.canReadForum(), guild, userId, member, isStaff);

            if (errorRead.isEmpty()) {
                serializeForumData(this.response, guild, user);
            } else {
                writeForumData(this.response, guild, 0, 0, 0, null);
            }

            this.response.appendInt(guild.canReadForum().state);
            this.response.appendInt(guild.canPostMessages().state);
            this.response.appendInt(guild.canPostThreads().state);
            this.response.appendInt(guild.canModForum().state);
            this.response.appendString(errorRead);
            this.response.appendString(permissionError(guild.canPostMessages(), guild, userId, member, isStaff));
            this.response.appendString(permissionError(guild.canPostThreads(), guild, userId, member, isStaff));
            this.response.appendString(permissionError(guild.canModForum(), guild, userId, member, isStaff));
            this.response.appendString(""); // citizen
            this.response.appendBoolean(guild.getOwnerId() == userId);
            this.response.appendBoolean(isStaff);
        } catch (Exception e) {
            LOGGER.error("Caught exception", e);
            return new ConnectionErrorComposer(500).compose();
        }

        return this.response;
    }

    public Guild getGuild() {
        return guild;
    }

    public User getUser() {
        return user;
    }
}
