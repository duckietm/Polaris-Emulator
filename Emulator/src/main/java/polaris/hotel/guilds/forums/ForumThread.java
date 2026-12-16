package polaris.hotel.guilds.forums;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.guilds.Guild;
import polaris.hotel.users.User;
import polaris.messages.ISerialize;
import polaris.messages.ServerMessage;
import polaris.plugin.events.guilds.forums.GuildForumThreadBeforeCreated;
import polaris.plugin.events.guilds.forums.GuildForumThreadCreated;

public class ForumThread implements Runnable, ISerialize {
    private static final Logger LOGGER = LoggerFactory.getLogger(ForumThread.class);

    // Read and written by every client opening a forum: concurrent maps, and a guild's set only once it is complete.
    private static final Map<Integer, Set<ForumThread>> guildThreadsCache = new ConcurrentHashMap<>();
    private static final Map<Integer, ForumThread> forumThreadsCache = new ConcurrentHashMap<>();
    private final int threadId;
    private final int guildId;
    private final int openerId;
    private final String subject;
    private final int createdAt;
    private final Map<Integer, ForumThreadComment> comments;
    private int postsCount;
    private int updatedAt;
    private ForumThreadState state;
    private boolean pinned;
    private boolean locked;
    private int adminId;
    private boolean needsUpdate;
    private boolean hasCommentsLoaded;
    private int commentIndex;
    private ForumThreadComment lastComment;

    public ForumThread(
            int threadId,
            int guildId,
            int openerId,
            String subject,
            int postsCount,
            int createdAt,
            int updatedAt,
            ForumThreadState state,
            boolean pinned,
            boolean locked,
            int adminId,
            ForumThreadComment lastComment) {
        this.threadId = threadId;
        this.guildId = guildId;
        this.openerId = openerId;
        this.subject = subject;
        this.postsCount = postsCount;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.state = state;
        this.pinned = pinned;
        this.locked = locked;
        this.adminId = adminId;
        this.lastComment = lastComment;
        this.comments = new HashMap<>();
        this.needsUpdate = false;
        this.hasCommentsLoaded = false;
        this.commentIndex = 0;
    }

    public ForumThread(ResultSet set) throws SQLException {
        this.threadId = set.getInt("id");
        this.guildId = set.getInt("guild_id");
        this.openerId = set.getInt("opener_id");
        this.subject = set.getString("subject");
        this.postsCount = set.getInt("posts_count");
        this.createdAt = set.getInt("created_at");
        this.updatedAt = set.getInt("updated_at");
        this.state = ForumThreadState.fromValue(set.getInt("state"));
        this.pinned = set.getInt("pinned") > 0;
        this.locked = set.getInt("locked") > 0;
        this.adminId = set.getInt("admin_id");
        this.lastComment = null;

        try {
            this.lastComment = ForumThreadComment.getById(set.getInt("last_comment_id"));
        } catch (SQLException e) {
            LOGGER.error("ForumThread last_comment_id exception", e);
        }

        this.comments = new HashMap<>();
        this.needsUpdate = false;
        this.hasCommentsLoaded = false;
        this.commentIndex = 0;
    }

    public static ForumThread create(Guild guild, User opener, String subject, String message) throws Exception {
        ForumThread createdThread = null;

        if (Emulator.getPluginManager()
                .fireEvent(new GuildForumThreadBeforeCreated(guild, opener, subject, message))
                .isCancelled()) return null;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO `guilds_forums_threads`(`guild_id`, `opener_id`, `subject`, `created_at`, `updated_at`) VALUES (?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            int timestamp = Emulator.getIntUnixTimestamp();

            statement.setInt(1, guild.getId());
            statement.setInt(2, opener.getUserInfo().getId());
            statement.setString(3, subject);
            statement.setInt(4, timestamp);
            statement.setInt(5, timestamp);

            if (statement.executeUpdate() < 1) return null;

            try (ResultSet set = statement.getGeneratedKeys()) {
                if (set.next()) {
                    int threadId = set.getInt(1);
                    createdThread = new ForumThread(
                            threadId,
                            guild.getId(),
                            opener.getUserInfo().getId(),
                            subject,
                            0,
                            timestamp,
                            timestamp,
                            ForumThreadState.OPEN,
                            false,
                            false,
                            0,
                            null);
                    cacheThread(createdThread);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        // ForumThreadComment.create() opens its OWN connection; do it after the
        // thread's connection has been released to avoid holding two pooled
        // connections simultaneously per forum-thread creation.
        if (createdThread != null) {
            ForumThreadComment comment = ForumThreadComment.create(createdThread, opener, message);
            createdThread.addComment(comment);

            Emulator.getPluginManager().fireEvent(new GuildForumThreadCreated(createdThread));
        }

        return createdThread;
    }

    /**
     * The guild's threads, loaded once. The empty set used to be cached before the query ran, so a second reader
     * after a restart saw no threads or only some, and a failed query left the forum empty until the next restart.
     */
    public static Set<ForumThread> getByGuildId(int guildId) {
        Set<ForumThread> cached = guildThreadsCache.get(guildId);
        if (cached != null) return cached;

        Set<ForumThread> threads = ConcurrentHashMap.newKeySet();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT A.*, B.`id` AS `last_comment_id` " + "FROM guilds_forums_threads A "
                                + "LEFT JOIN ("
                                + "SELECT `thread_id`, MAX(`id`) AS `id`, MAX(`created_at`) AS `created_at` "
                                + "FROM `guilds_forums_comments` "
                                + "GROUP BY `thread_id`"
                                + ") B ON A.`id` = B.`thread_id` "
                                + "WHERE A.`guild_id` = ? "
                                + "ORDER BY A.`pinned` DESC, B.`created_at` DESC ")) {
            statement.setInt(1, guildId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    ForumThread thread = new ForumThread(set);
                    threads.add(thread);
                    forumThreadsCache.put(thread.threadId, thread);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return threads;
        }

        // A thread created while the query ran was cached into a set of its own: keep it too.
        return guildThreadsCache.merge(guildId, threads, (existing, loaded) -> {
            loaded.addAll(existing);
            return loaded;
        });
    }

    public static ForumThread getById(int threadId) throws SQLException {
        ForumThread foundThread = forumThreadsCache.get(threadId);

        if (foundThread != null) return foundThread;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT A.*, B.`id` AS `last_comment_id` " + "FROM guilds_forums_threads A "
                                + "LEFT JOIN ("
                                + "SELECT `thread_id`, MAX(`id`) AS `id`, MAX(`created_at`) AS `created_at` "
                                + "FROM `guilds_forums_comments` "
                                + "GROUP BY `thread_id`"
                                + ") B ON A.`id` = B.`thread_id` "
                                + "WHERE A.`id` = ? "
                                + "ORDER BY A.`pinned` DESC, B.`created_at` DESC "
                                + "LIMIT 1")) {
            statement.setInt(1, threadId);

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    foundThread = new ForumThread(set);
                    cacheThread(foundThread);
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return foundThread;
    }

    private static void cacheThread(ForumThread thread) {
        forumThreadsCache.put(thread.threadId, thread);
        // Only a guild whose threads are cached gets the new one; an uncached guild loads it with the rest.
        guildThreadsCache.computeIfPresent(thread.guildId, (_, threads) -> {
            threads.add(thread);
            return threads;
        });
    }

    public static void clearCacheForGuild(int guildId) {
        Set<ForumThread> threads = guildThreadsCache.remove(guildId);
        if (threads != null) {
            for (ForumThread thread : threads) {
                forumThreadsCache.remove(thread.threadId);
            }
        }
    }

    public static void clearCache() {
        for (Set<ForumThread> threads : guildThreadsCache.values()) {
            for (ForumThread thread : threads) {
                thread.run();
            }
        }

        forumThreadsCache.clear();
        guildThreadsCache.clear();
    }

    public int getThreadId() {
        return threadId;
    }

    public int getGuildId() {
        return guildId;
    }

    public int getOpenerId() {
        return openerId;
    }

    public String getSubject() {
        return subject;
    }

    public int getCreatedAt() {
        return createdAt;
    }

    public int getPostsCount() {
        return postsCount;
    }

    public void setPostsCount(int postsCount) {
        this.postsCount = postsCount;
        this.needsUpdate = true;
    }

    public int getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(int updatedAt) {
        this.updatedAt = updatedAt;
        this.needsUpdate = true;
    }

    public ForumThreadState getState() {
        return state;
    }

    public void setState(ForumThreadState state) {
        this.state = state;
        this.needsUpdate = true;
    }

    public boolean isPinned() {
        return pinned;
    }

    public void setPinned(boolean pinned) {
        this.pinned = pinned;
        this.needsUpdate = true;
    }

    public boolean isLocked() {
        return locked;
    }

    public void setLocked(boolean locked) {
        this.locked = locked;
        this.needsUpdate = true;
    }

    public int getAdminId() {
        return adminId;
    }

    public void setAdminId(int adminId) {
        this.adminId = adminId;
        this.needsUpdate = true;
    }

    public ForumThreadComment getLastComment() {
        return lastComment;
    }

    public void setLastComment(ForumThreadComment lastComment) {
        this.lastComment = lastComment;
    }

    private void loadComments() {
        if (this.hasCommentsLoaded) return;

        synchronized (this.comments) {
            this.hasCommentsLoaded = true;

            commentIndex = 0;
            this.comments.clear();

            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM `guilds_forums_comments` WHERE `thread_id` = ? ORDER BY `id`")) {
                statement.setInt(1, this.threadId);
                ResultSet set = statement.executeQuery();

                while (set.next()) {
                    ForumThreadComment comment = new ForumThreadComment(set);
                    addComment(comment);
                }
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
            }
        }
    }

    public void addComment(ForumThreadComment comment) {
        this.comments.put(comment.getCommentId(), comment);
        comment.setIndex(this.commentIndex);
        this.commentIndex++;
        this.lastComment = comment;
    }

    public Collection<ForumThreadComment> getComments() {
        if (!this.hasCommentsLoaded) {
            loadComments();
        }

        return this.comments.values();
    }

    public Collection<ForumThreadComment> getComments(int limit, int offset) {
        if (!this.hasCommentsLoaded) {
            loadComments();
        }

        synchronized (this.comments) {
            ArrayList<ForumThreadComment> limitedComments = new ArrayList<>();

            List<ForumThreadComment> comments = new ArrayList<>(this.comments.values());
            comments.sort(Comparator.comparingInt(ForumThreadComment::getIndex));

            Iterator<ForumThreadComment> iterator = comments.iterator();

            for (; offset > 0; --offset) {
                if (!iterator.hasNext()) break;

                iterator.next();
            }

            for (; limit > 0; --limit) {
                if (!iterator.hasNext()) break;

                limitedComments.add(iterator.next());
            }

            return limitedComments;
        }
    }

    public ForumThreadComment getCommentById(int commentId) {
        if (!this.hasCommentsLoaded) {
            loadComments();
        }

        synchronized (this.comments) {
            return this.comments.get(commentId);
        }
    }

    /** For a reader the server does not know: nothing counts as unread. */
    @Override
    public void serialize(ServerMessage message) {
        this.serialize(message, Integer.MAX_VALUE);
    }

    /**
     * The thread as one reader sees it: its unread comments are those posted after the reader last viewed the
     * forum. The count was every comment the first time a thread was sent after a start, for every reader, and 0
     * from then on.
     */
    public void serialize(ServerMessage message, int lastSeenAt) {
        User opener = Emulator.getGameEnvironment().getUserManager().getUser(this.openerId);
        User admin = Emulator.getGameEnvironment().getUserManager().getUser(this.adminId);

        Collection<ForumThreadComment> comments = this.getComments();
        int totalComments = comments.size();
        int newComments;
        synchronized (this.comments) {
            newComments = unreadSince(comments, lastSeenAt);
        }
        ForumThreadComment lastComment = this.lastComment;

        if (lastComment == null) {
            for (ForumThreadComment comment : comments) {
                if (lastComment == null || lastComment.getCreatedAt() < comment.getCreatedAt()) {
                    lastComment = comment;
                }
            }
            this.lastComment = lastComment;
        }

        User lastAuthor = lastComment != null ? lastComment.getUser() : null;

        int nowTimestamp = Emulator.getIntUnixTimestamp();
        message.appendInt(this.threadId);
        message.appendInt(this.openerId);
        message.appendString(opener != null ? opener.getUserInfo().getUsername() : "");
        message.appendString(this.subject);
        message.appendBoolean(this.pinned);
        message.appendBoolean(this.locked);
        message.appendInt(nowTimestamp - this.createdAt);
        message.appendInt(totalComments); // total comments
        message.appendInt(newComments); // unread comments
        message.appendInt(lastComment != null ? lastComment.getCommentId() : 0); // last message id

        message.appendInt(lastAuthor != null ? lastAuthor.getUserInfo().getId() : -1);
        message.appendString(lastAuthor != null ? lastAuthor.getUserInfo().getUsername() : "");
        message.appendInt(nowTimestamp - (lastComment != null ? lastComment.getCreatedAt() : this.updatedAt));
        message.appendByte(this.state.getStateId());
        message.appendInt(this.adminId);
        message.appendString(admin != null ? admin.getUserInfo().getUsername() : "");
        message.appendInt(this.threadId);
    }

    static int unreadSince(Collection<ForumThreadComment> comments, int lastSeenAt) {
        int unread = 0;

        for (ForumThreadComment comment : comments) {
            if (comment.getCreatedAt() > lastSeenAt) unread++;
        }

        return unread;
    }

    @Override
    public void run() {
        if (!this.needsUpdate) return;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE `guilds_forums_threads` SET `posts_count` = ?, `updated_at` = ?, `state` = ?, `pinned` = ?, `locked` = ?, `admin_id` = ? WHERE `id` = ?")) {
            statement.setInt(1, this.postsCount);
            statement.setInt(2, this.updatedAt);
            statement.setInt(3, this.state.getStateId());
            statement.setInt(4, this.pinned ? 1 : 0);
            statement.setInt(5, this.locked ? 1 : 0);
            statement.setInt(6, this.adminId);
            statement.setInt(7, this.threadId);
            statement.execute();

            this.needsUpdate = false;
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }
}
