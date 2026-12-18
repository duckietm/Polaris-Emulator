package polaris.hotel.messenger.history;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;

public final class JdbcMessengerHistoryRepository implements MessengerHistoryRepository {
    private static final int CLEANUP_BATCH_SIZE = 1000;
    /** How many legacy chatlog lines a direct conversation takes along when it gets its first stored message. */
    static final int LEGACY_ADOPT_LIMIT = 500;

    /**
     * Users whose legacy private chatlogs have already been brought across. A repository
     * is built per call, so this is shared; the backfill is idempotent, so an eviction
     * only costs one extra run.
     */
    private static final com.github.benmanes.caffeine.cache.Cache<Integer, Boolean> MIGRATED_USERS =
            com.github.benmanes.caffeine.cache.Caffeine.newBuilder()
                    .maximumSize(50_000)
                    .expireAfterWrite(java.time.Duration.ofHours(12))
                    .build();

    private final DataSource dataSource;

    public JdbcMessengerHistoryRepository(DataSource dataSource) {
        if (dataSource == null) throw new IllegalArgumentException("dataSource is required");
        this.dataSource = dataSource;
    }

    @Override
    public List<MessengerConversationSummary> listConversations(int userId) {
        ensureLegacyDirectConversations(userId);

        String sql = """
                SELECT c.id, c.type,
                       CASE WHEN c.type = 'direct' THEN COALESCE(MAX(CASE WHEN peer.user_id <> ? THEN peer.user_id END), 0) ELSE 0 END AS participant_id,
                       COALESCE(c.name, MAX(CASE WHEN peer.user_id <> ? THEN users.username END), '') AS display_name,
                       COALESCE(MAX(m.id), 0) AS last_message_id,
                       COUNT(DISTINCT CASE WHEN m.id > COALESCE(member.last_read_message_id, 0) AND m.sender_id <> ? THEN m.id END) AS unread_count,
                       UNIX_TIMESTAMP(c.updated_at) AS updated_at
                FROM messenger_members member
                JOIN messenger_conversations c ON c.id = member.conversation_id
                JOIN messenger_members peer ON peer.conversation_id = c.id AND peer.left_at IS NULL
                LEFT JOIN users ON users.id = peer.user_id
                LEFT JOIN messenger_messages m ON m.conversation_id = c.id
                WHERE member.user_id = ? AND member.left_at IS NULL
                GROUP BY c.id, c.type, c.name, member.last_read_message_id, c.updated_at
                ORDER BY c.updated_at DESC
                """;
        List<MessengerConversationSummary> summaries = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            statement.setInt(3, userId);
            statement.setInt(4, userId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    summaries.add(new MessengerConversationSummary(
                            result.getLong("id"),
                            ConversationType.valueOf(result.getString("type").toUpperCase()),
                            result.getInt("participant_id"),
                            result.getString("display_name"),
                            result.getLong("last_message_id"),
                            result.getInt("unread_count"),
                            result.getLong("updated_at")));
                }
            }
            return summaries;
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to list messenger conversations", exception);
        }
    }

    @Override
    public boolean isActiveMember(long conversationId, int userId) {
        String sql =
                "SELECT 1 FROM messenger_members WHERE conversation_id = ? AND user_id = ? AND left_at IS NULL LIMIT 1";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            statement.setInt(2, userId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to validate messenger membership", exception);
        }
    }

    @Override
    public List<Integer> listActiveMemberIds(long conversationId) {
        String sql = "SELECT user_id FROM messenger_members WHERE conversation_id = ? AND left_at IS NULL";
        List<Integer> userIds = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) userIds.add(result.getInt("user_id"));
            }
            return userIds;
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to list messenger members", exception);
        }
    }

    @Override
    public List<MessengerStoredMessage> loadHistory(long conversationId, int userId, long beforeMessageId, int limit) {
        // Direct conversations adopted from chatlogs_private have no rows in
        // messenger_messages, so they can only be read from the legacy table.
        // Everything this emulator stores goes to messenger_messages, so the
        // legacy read must stay a fallback — routing every direct conversation
        // to it hides each message sent since the conversation was adopted.
        // Deciding on the conversation rather than on the current page keeps
        // paging from falling back once it reaches the oldest message.
        if (!hasStoredMessages(conversationId)) {
            int[] directParticipants = findDirectParticipants(conversationId, userId);
            if (directParticipants != null) {
                return loadLegacyDirectHistory(
                        conversationId, directParticipants[0], directParticipants[1], beforeMessageId, limit);
            }
        }

        String sql = """
                SELECT m.id, m.conversation_id, m.sender_id, m.type, m.message, m.metadata,
                       UNIX_TIMESTAMP(m.created_at) AS created_at
                FROM messenger_messages m
                JOIN messenger_members member
                  ON member.conversation_id = m.conversation_id AND member.user_id = ?
                WHERE m.conversation_id = ?
                  AND (? = 0 OR m.id < ?)
                  AND (member.joined_message_id IS NULL OR m.id >= member.joined_message_id)
                  AND (member.left_message_id IS NULL OR m.id <= member.left_message_id)
                ORDER BY m.id DESC
                LIMIT ?
                """;
        List<MessengerStoredMessage> messages = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setLong(2, conversationId);
            statement.setLong(3, beforeMessageId);
            statement.setLong(4, beforeMessageId);
            statement.setInt(5, limit + 1);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    messages.add(new MessengerStoredMessage(
                            result.getLong("id"),
                            result.getLong("conversation_id"),
                            result.getInt("sender_id"),
                            result.getInt("type"),
                            result.getString("message"),
                            result.getString("metadata"),
                            result.getLong("created_at")));
                }
            }
            return messages;
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to load messenger history", exception);
        }
    }

    /**
     * Brings a user's pre-messenger_conversations private chatlogs across, once.
     *
     * <p>This used to run on every {@code listConversations} call - so on every console
     * open and every "mark as read" - and it is the heaviest thing here: an
     * {@code INSERT ... SELECT ... GROUP BY} over all of that user's rows in
     * {@code chatlogs_private}, which is MyISAM and takes a table lock, followed by an
     * {@code INSERT IGNORE ... SELECT} whose {@code SUBSTRING_INDEX(direct_key, ...)}
     * conditions cannot use an index and so scan {@code messenger_conversations} twice.
     *
     * <p>The backfill is idempotent, so remembering who has had it is enough; a bounded
     * cache means an entry evicted after a long uptime only costs one extra run.
     */
    private void ensureLegacyDirectConversations(int userId) {
        if (MIGRATED_USERS.asMap().putIfAbsent(userId, Boolean.TRUE) != null) {
            return;
        }

        try {
            this.runLegacyBackfill(userId);
        } catch (RuntimeException exception) {
            // Not migrated after all: let the next call try again.
            MIGRATED_USERS.invalidate(userId);
            throw exception;
        }
    }

    private void runLegacyBackfill(int userId) {
        String conversationsSql = """
                INSERT INTO messenger_conversations (type, direct_key, created_at, updated_at)
                SELECT 'direct',
                       CONCAT(LEAST(user_from_id, user_to_id), ':', GREATEST(user_from_id, user_to_id)),
                       MIN(FROM_UNIXTIME(timestamp)),
                       MAX(FROM_UNIXTIME(timestamp))
                FROM chatlogs_private
                WHERE (user_from_id = ? OR user_to_id = ?)
                  AND user_from_id > 0
                  AND user_to_id > 0
                  AND user_from_id <> user_to_id
                GROUP BY LEAST(user_from_id, user_to_id), GREATEST(user_from_id, user_to_id)
                ON DUPLICATE KEY UPDATE updated_at = GREATEST(updated_at, VALUES(updated_at))
                """;
        String membersSql = """
                INSERT IGNORE INTO messenger_members (conversation_id, user_id)
                SELECT id, CAST(SUBSTRING_INDEX(direct_key, ':', 1) AS UNSIGNED)
                FROM messenger_conversations
                WHERE type = 'direct'
                  AND (SUBSTRING_INDEX(direct_key, ':', 1) = ? OR SUBSTRING_INDEX(direct_key, ':', -1) = ?)
                UNION ALL
                SELECT id, CAST(SUBSTRING_INDEX(direct_key, ':', -1) AS UNSIGNED)
                FROM messenger_conversations
                WHERE type = 'direct'
                  AND (SUBSTRING_INDEX(direct_key, ':', 1) = ? OR SUBSTRING_INDEX(direct_key, ':', -1) = ?)
                """;
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(conversationsSql)) {
                statement.setInt(1, userId);
                statement.setInt(2, userId);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(membersSql)) {
                statement.setInt(1, userId);
                statement.setInt(2, userId);
                statement.setInt(3, userId);
                statement.setInt(4, userId);
                statement.executeUpdate();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to initialize legacy messenger conversations", exception);
        }
    }

    private boolean hasStoredMessages(long conversationId) {
        String sql = "SELECT 1 FROM messenger_messages WHERE conversation_id = ? LIMIT 1";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to inspect stored messenger history", exception);
        }
    }

    private int[] findDirectParticipants(long conversationId, int userId) {
        String sql = "SELECT direct_key FROM messenger_conversations WHERE id = ? AND type = 'direct'";
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return null;

                String[] participantIds = result.getString("direct_key").split(":", 2);
                if (participantIds.length != 2) return null;

                int firstUserId = Integer.parseInt(participantIds[0]);
                int secondUserId = Integer.parseInt(participantIds[1]);
                if (firstUserId != userId && secondUserId != userId) return null;

                return new int[] {firstUserId, secondUserId};
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to resolve direct messenger conversation", exception);
        }
    }

    private List<MessengerStoredMessage> loadLegacyDirectHistory(
            long conversationId, int firstUserId, int secondUserId, long beforeMessageId, int limit) {
        // One page per direction, each read newest first through idx_chatlogs_private_pair, then the newest of
        // both: an OR across the two directions could only use one single-column index and filter the rest.
        String sql = """
                (SELECT id, user_from_id, message, timestamp
                 FROM chatlogs_private
                 WHERE user_from_id = ? AND user_to_id = ? AND (? = 0 OR id < ?)
                 ORDER BY id DESC
                 LIMIT ?)
                UNION
                (SELECT id, user_from_id, message, timestamp
                 FROM chatlogs_private
                 WHERE user_from_id = ? AND user_to_id = ? AND (? = 0 OR id < ?)
                 ORDER BY id DESC
                 LIMIT ?)
                ORDER BY id DESC
                LIMIT ?
                """;
        List<MessengerStoredMessage> messages = new ArrayList<>();
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            int[][] directions = {{firstUserId, secondUserId}, {secondUserId, firstUserId}};
            int index = 1;
            for (int[] direction : directions) {
                statement.setInt(index++, direction[0]);
                statement.setInt(index++, direction[1]);
                statement.setLong(index++, beforeMessageId);
                statement.setLong(index++, beforeMessageId);
                statement.setInt(index++, limit + 1);
            }
            statement.setInt(index, limit + 1);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    messages.add(new MessengerStoredMessage(
                            result.getLong("id"),
                            conversationId,
                            result.getInt("user_from_id"),
                            0,
                            result.getString("message"),
                            null,
                            result.getLong("timestamp")));
                }
            }
            return messages;
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to load legacy direct messenger history", exception);
        }
    }

    @Override
    public MessengerStoredMessage storeDirectMessage(
            int senderId, int recipientId, int type, String message, String metadata) {
        String conversationSql =
                "INSERT INTO messenger_conversations (type, direct_key) VALUES ('direct', ?) ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id), updated_at = CURRENT_TIMESTAMP";
        String memberSql =
                "INSERT INTO messenger_members (conversation_id, user_id) VALUES (?, ?) ON DUPLICATE KEY UPDATE left_at = NULL, left_message_id = NULL";
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                long conversationId;
                try (PreparedStatement statement =
                        connection.prepareStatement(conversationSql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, MessengerHistoryService.directKey(senderId, recipientId));
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("missing conversation id");
                        conversationId = keys.getLong(1);
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(memberSql)) {
                    statement.setLong(1, conversationId);
                    statement.setInt(2, senderId);
                    statement.addBatch();
                    statement.setLong(1, conversationId);
                    statement.setInt(2, recipientId);
                    statement.addBatch();
                    statement.executeBatch();
                }
                adoptLegacyDirectHistory(connection, conversationId, senderId, recipientId);
                MessengerStoredMessage stored =
                        insertMessage(connection, conversationId, senderId, type, message, metadata);
                connection.commit();
                return stored;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to store direct messenger message", exception);
        }
    }

    /**
     * The first message stored for a direct conversation brings its legacy chatlogs_private lines across (the newest
     * {@value #LEGACY_ADOPT_LIMIT}, oldest first): history reads messenger_messages alone once it has a row, so without
     * this every line from before the conversation's first stored message would vanish from the history.
     */
    private void adoptLegacyDirectHistory(Connection connection, long conversationId, int firstUserId, int secondUserId)
            throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("SELECT 1 FROM messenger_messages WHERE conversation_id = ? LIMIT 1")) {
            statement.setLong(1, conversationId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) return;
            }
        }

        // This runs inside the send transaction, so each direction is read newest first through
        // idx_chatlogs_private_pair and at most LEGACY_ADOPT_LIMIT rows of it are touched.
        String sql = """
                INSERT INTO messenger_messages (conversation_id, sender_id, type, message, metadata, created_at)
                SELECT ?, legacy.user_from_id, 0, LEFT(legacy.message, 255), NULL, FROM_UNIXTIME(legacy.timestamp)
                FROM (
                    (SELECT id, user_from_id, message, timestamp
                     FROM chatlogs_private
                     WHERE user_from_id = ? AND user_to_id = ? AND message <> ''
                     ORDER BY id DESC
                     LIMIT ?)
                    UNION
                    (SELECT id, user_from_id, message, timestamp
                     FROM chatlogs_private
                     WHERE user_from_id = ? AND user_to_id = ? AND message <> ''
                     ORDER BY id DESC
                     LIMIT ?)
                    ORDER BY id DESC
                    LIMIT ?
                ) legacy
                ORDER BY legacy.id ASC
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, conversationId);
            statement.setInt(2, firstUserId);
            statement.setInt(3, secondUserId);
            statement.setInt(4, LEGACY_ADOPT_LIMIT);
            statement.setInt(5, secondUserId);
            statement.setInt(6, firstUserId);
            statement.setInt(7, LEGACY_ADOPT_LIMIT);
            statement.setInt(8, LEGACY_ADOPT_LIMIT);
            statement.executeUpdate();
        }
    }

    @Override
    public MessengerStoredMessage storeConversationMessage(
            long conversationId, int senderId, int type, String message, String metadata) {
        try (Connection connection = dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                MessengerStoredMessage stored =
                        insertMessage(connection, conversationId, senderId, type, message, metadata);
                connection.commit();
                return stored;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to store messenger message", exception);
        }
    }

    private MessengerStoredMessage insertMessage(
            Connection connection, long conversationId, int senderId, int type, String message, String metadata)
            throws SQLException {
        String sql =
                "INSERT INTO messenger_messages (conversation_id, sender_id, type, message, metadata) VALUES (?, ?, ?, ?, ?)";
        long messageId;
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setLong(1, conversationId);
            statement.setInt(2, senderId);
            statement.setInt(3, type);
            statement.setString(4, message);
            statement.setString(5, metadata);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) throw new SQLException("missing message id");
                messageId = keys.getLong(1);
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE messenger_conversations SET updated_at = CURRENT_TIMESTAMP WHERE id = ?")) {
            statement.setLong(1, conversationId);
            statement.executeUpdate();
        }
        return new MessengerStoredMessage(
                messageId, conversationId, senderId, type, message, metadata, System.currentTimeMillis() / 1000L);
    }

    @Override
    public boolean markRead(long conversationId, int userId, long messageId) {
        String sql = """
                UPDATE messenger_members member
                SET member.last_read_message_id = GREATEST(COALESCE(member.last_read_message_id, 0), ?)
                WHERE member.conversation_id = ?
                  AND member.user_id = ?
                  AND member.left_at IS NULL
                  AND EXISTS (
                      SELECT 1
                      FROM messenger_messages message
                      WHERE message.id = ?
                        AND message.conversation_id = member.conversation_id
                        AND (member.joined_message_id IS NULL OR message.id >= member.joined_message_id)
                        AND (member.left_message_id IS NULL OR message.id <= member.left_message_id)
                  )
                """;
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, messageId);
            statement.setLong(2, conversationId);
            statement.setInt(3, userId);
            statement.setLong(4, messageId);
            return statement.executeUpdate() == 1;
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to update messenger read cursor", exception);
        }
    }

    @Override
    public void cleanupRetention(int days, int maxMessagesPerConversation) {
        String deleteExpired =
                "DELETE FROM messenger_messages WHERE created_at < UTC_TIMESTAMP() - INTERVAL ? DAY LIMIT ?";
        String deleteOverflow = """
                DELETE messages FROM messenger_messages messages
                JOIN (
                    SELECT overflow_rows.id
                    FROM (
                        SELECT older.id
                        FROM messenger_messages older
                        JOIN messenger_messages newer
                          ON newer.conversation_id = older.conversation_id
                         AND newer.id > older.id
                        GROUP BY older.id
                        HAVING COUNT(newer.id) >= ?
                        LIMIT ?
                    ) overflow_rows
                ) doomed ON doomed.id = messages.id
                """;
        try (Connection connection = dataSource.getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(deleteExpired)) {
                statement.setInt(1, days);
                statement.setInt(2, CLEANUP_BATCH_SIZE);
                statement.executeUpdate();
            }
            try (PreparedStatement statement = connection.prepareStatement(deleteOverflow)) {
                statement.setInt(1, maxMessagesPerConversation);
                statement.setInt(2, CLEANUP_BATCH_SIZE);
                statement.executeUpdate();
            }
        } catch (SQLException exception) {
            throw new IllegalStateException("failed to clean messenger history", exception);
        }
    }
}
