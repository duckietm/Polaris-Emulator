package polaris.hotel.guilds.invitations;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import javax.sql.DataSource;
import polaris.hotel.guilds.GuildRank;
import polaris.util.SqlLikeEscaper;

/** {@link GroupInvitationStore} on the hotel database ({@code group_invitations}, {@code guilds_members}). */
public final class JdbcGroupInvitationStore implements GroupInvitationStore {
    private static final String COLUMNS = "i.id, i.guild_id, i.user_id, i.inviter_id, i.room_id, i.created_at";

    private final Supplier<DataSource> dataSource;

    public JdbcGroupInvitationStore(Supplier<DataSource> dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @FunctionalInterface
    private interface Work<T> {
        T run(Connection connection) throws SQLException;
    }

    private Connection connection() throws SQLException {
        DataSource source = this.dataSource.get();
        if (source == null) throw new SQLException("No database");
        return source.getConnection();
    }

    /** Runs the work in one transaction: committed when it returns, rolled back when it throws. */
    private <T> T transaction(Work<T> work) throws SQLException {
        try (Connection connection = this.connection()) {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    private <T> T read(Work<T> work) throws SQLException {
        try (Connection connection = this.connection()) {
            return work.run(connection);
        }
    }

    @Override
    public Created create(int guildId, int userId, int inviterId, int roomId, int now) throws SQLException {
        try {
            return this.transaction(connection -> {
                int level = level(connection, guildId, userId);
                if (level >= 0 && level < GuildRank.REQUESTED.type) {
                    return new Created(GroupInvitationResults.ALREADY_MEMBER, null);
                }
                if (level == GuildRank.DELETED.type) return new Created(GroupInvitationResults.GROUP_GONE, null);

                GroupInvitation pending = pendingFor(connection, guildId, userId, true);
                if (pending != null) {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "UPDATE group_invitations SET inviter_id = ?, room_id = ?, created_at = ? WHERE id = ?")) {
                        statement.setInt(1, inviterId);
                        statement.setInt(2, roomId);
                        statement.setInt(3, now);
                        statement.setInt(4, pending.id());
                        statement.executeUpdate();
                    }
                    return new Created(
                            GroupInvitationResults.ALREADY_INVITED,
                            new GroupInvitation(pending.id(), guildId, userId, inviterId, roomId, now, ""));
                }

                if (membershipsOf(connection, userId) >= MAX_MEMBERSHIPS) {
                    return new Created(GroupInvitationResults.MEMBERSHIP_LIMIT, null);
                }
                if (membersOf(connection, guildId) >= MAX_MEMBERS) {
                    return new Created(GroupInvitationResults.GROUP_FULL, null);
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO group_invitations (guild_id, user_id, inviter_id, room_id, created_at)"
                                + " VALUES (?, ?, ?, ?, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
                    statement.setInt(1, guildId);
                    statement.setInt(2, userId);
                    statement.setInt(3, inviterId);
                    statement.setInt(4, roomId);
                    statement.setInt(5, now);
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("No invitation id");
                        return new Created(
                                GroupInvitationResults.OK,
                                new GroupInvitation(keys.getInt(1), guildId, userId, inviterId, roomId, now, ""));
                    }
                }
            });
        } catch (SQLIntegrityConstraintViolationException _) {
            // Another invite of the same user to the same group won the unique key.
            return new Created(GroupInvitationResults.ALREADY_INVITED, null);
        }
    }

    @Override
    public Accepted accept(int invitationId, int userId, int now) throws SQLException {
        return this.transaction(connection -> {
            GroupInvitation invitation = byId(connection, invitationId, true);
            if (invitation == null || invitation.userId() != userId) {
                return new Accepted(GroupInvitationResults.INVITATION_GONE, false);
            }
            int guildId = invitation.guildId();
            int level = level(connection, guildId, userId);
            if (level >= 0 && level < GuildRank.REQUESTED.type) {
                deleteById(connection, invitationId);
                return new Accepted(GroupInvitationResults.ALREADY_MEMBER, false);
            }
            if (level == GuildRank.DELETED.type) {
                deleteById(connection, invitationId);
                return new Accepted(GroupInvitationResults.GROUP_GONE, false);
            }
            if (membershipsOf(connection, userId) >= MAX_MEMBERSHIPS) {
                return new Accepted(GroupInvitationResults.MEMBERSHIP_LIMIT, false);
            }
            if (membersOf(connection, guildId) >= MAX_MEMBERS) {
                return new Accepted(GroupInvitationResults.GROUP_FULL, false);
            }

            boolean wasRequest = level == GuildRank.REQUESTED.type;
            if (wasRequest) {
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE guilds_members SET level_id = ?, member_since = ? WHERE guild_id = ? AND user_id = ?"
                                + " AND level_id = ?")) {
                    statement.setInt(1, GuildRank.MEMBER.type);
                    statement.setInt(2, now);
                    statement.setInt(3, guildId);
                    statement.setInt(4, userId);
                    statement.setInt(5, GuildRank.REQUESTED.type);
                    if (statement.executeUpdate() != 1) throw new SQLException("Join request changed meanwhile");
                }
            } else {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO guilds_members (guild_id, user_id, member_since, level_id) VALUES (?, ?, ?, ?)")) {
                    statement.setInt(1, guildId);
                    statement.setInt(2, userId);
                    statement.setInt(3, now);
                    statement.setInt(4, GuildRank.MEMBER.type);
                    statement.executeUpdate();
                }
            }
            deleteById(connection, invitationId);
            return new Accepted(GroupInvitationResults.OK, wasRequest);
        });
    }

    @Override
    public GroupInvitation find(int invitationId) throws SQLException {
        return this.read(connection -> byId(connection, invitationId, false));
    }

    @Override
    public GroupInvitation delete(int invitationId) throws SQLException {
        return this.transaction(connection -> {
            GroupInvitation invitation = byId(connection, invitationId, true);
            if (invitation != null) deleteById(connection, invitationId);
            return invitation;
        });
    }

    @Override
    public GroupInvitation deleteFor(int guildId, int userId) throws SQLException {
        return this.transaction(connection -> {
            GroupInvitation invitation = pendingFor(connection, guildId, userId, true);
            if (invitation != null) deleteById(connection, invitation.id());
            return invitation;
        });
    }

    @Override
    public List<GroupInvitation> deleteAllFor(int userId) throws SQLException {
        return this.transaction(connection -> {
            List<GroupInvitation> invitations = list(
                    connection,
                    "SELECT " + COLUMNS + " FROM group_invitations i WHERE i.user_id = ? FOR UPDATE",
                    userId);
            try (PreparedStatement statement =
                    connection.prepareStatement("DELETE FROM group_invitations WHERE user_id = ?")) {
                statement.setInt(1, userId);
                statement.executeUpdate();
            }
            return invitations;
        });
    }

    @Override
    public List<GroupInvitation> forUser(int userId) throws SQLException {
        return this.read(connection -> list(
                connection,
                "SELECT " + COLUMNS + ", u.username AS inviter_name FROM group_invitations i"
                        + " LEFT JOIN users u ON u.id = i.inviter_id WHERE i.user_id = ? ORDER BY i.id DESC",
                userId));
    }

    @Override
    public List<GroupInvitation> forGuild(int guildId) throws SQLException {
        return this.read(connection ->
                list(connection, "SELECT " + COLUMNS + " FROM group_invitations i WHERE i.guild_id = ?", guildId));
    }

    @Override
    public List<InvitedMember> invitedMembers(int guildId, String query, int offset, int limit) throws SQLException {
        return this.read(connection -> {
            List<InvitedMember> members = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement("SELECT " + COLUMNS
                    + ", u.username, u.look FROM group_invitations i INNER JOIN users u ON u.id = i.user_id"
                    + " WHERE i.guild_id = ? AND u.username LIKE ? ORDER BY i.id DESC LIMIT ?, ?")) {
                statement.setInt(1, guildId);
                statement.setString(2, like(query));
                statement.setInt(3, Math.max(0, offset));
                statement.setInt(4, Math.max(0, limit));
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        members.add(new InvitedMember(
                                invitation(set, ""), set.getString("username"), set.getString("look")));
                    }
                }
            }
            return members;
        });
    }

    @Override
    public int countInvitedMembers(int guildId, String query) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM group_invitations i"
                    + " INNER JOIN users u ON u.id = i.user_id WHERE i.guild_id = ? AND u.username LIKE ?")) {
                statement.setInt(1, guildId);
                statement.setString(2, like(query));
                return single(statement);
            }
        });
    }

    @Override
    public int count(int userId) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT COUNT(*) FROM group_invitations WHERE user_id = ?")) {
                statement.setInt(1, userId);
                return single(statement);
            }
        });
    }

    @Override
    public int inviteMode(int userId) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT group_invite_mode FROM users_settings WHERE user_id = ?")) {
                statement.setInt(1, userId);
                return single(statement);
            }
        });
    }

    @Override
    public void saveInviteMode(int userId, int mode) throws SQLException {
        this.read(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("UPDATE users_settings SET group_invite_mode = ? WHERE user_id = ?")) {
                statement.setInt(1, mode);
                statement.setInt(2, userId);
                if (statement.executeUpdate() != 1) throw new SQLException("No settings row for user " + userId);
            }
            return null;
        });
    }

    @Override
    public int relation(int userId, int friendId) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT relation FROM messenger_friendships WHERE user_one_id = ? AND user_two_id = ? LIMIT 1")) {
                statement.setInt(1, userId);
                statement.setInt(2, friendId);
                try (ResultSet set = statement.executeQuery()) {
                    return set.next() ? set.getInt(1) : -1;
                }
            }
        });
    }

    @Override
    public boolean blockedEitherWay(int userId, int otherId) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT 1 FROM users_blocked WHERE (user_id = ? AND target_id = ?) OR (user_id = ? AND target_id = ?)"
                            + " LIMIT 1")) {
                statement.setInt(1, userId);
                statement.setInt(2, otherId);
                statement.setInt(3, otherId);
                statement.setInt(4, userId);
                try (ResultSet set = statement.executeQuery()) {
                    return set.next();
                }
            }
        });
    }

    @Override
    public List<Membership> memberships(int userId) throws SQLException {
        return this.read(connection -> {
            List<Membership> memberships = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT guild_id, level_id, member_since FROM guilds_members WHERE user_id = ? AND level_id < ? ORDER BY guild_id")) {
                statement.setInt(1, userId);
                statement.setInt(2, GuildRank.REQUESTED.type);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) memberships.add(new Membership(set.getInt(1), set.getInt(2), set.getInt(3)));
                }
            }
            return memberships;
        });
    }

    @Override
    public List<Ranked> trending(String query, int since, int offset, int limit) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT g.id, COUNT(m.id) AS joined FROM guilds g INNER JOIN guilds_members m ON m.guild_id = g.id"
                            + " WHERE m.member_since > ? AND m.level_id < ? AND g.name LIKE ? GROUP BY g.id"
                            + " ORDER BY joined DESC, g.id DESC LIMIT ?, ?")) {
                statement.setInt(1, since);
                statement.setInt(2, GuildRank.REQUESTED.type);
                statement.setString(3, like(query));
                statement.setInt(4, Math.max(0, offset));
                statement.setInt(5, Math.max(0, limit));
                return ranked(statement);
            }
        });
    }

    @Override
    public int countTrending(String query, int since) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT COUNT(DISTINCT g.id) FROM guilds g INNER JOIN guilds_members m ON m.guild_id = g.id"
                            + " WHERE m.member_since > ? AND m.level_id < ? AND g.name LIKE ?")) {
                statement.setInt(1, since);
                statement.setInt(2, GuildRank.REQUESTED.type);
                statement.setString(3, like(query));
                return single(statement);
            }
        });
    }

    @Override
    public List<Ranked> newest(String query, int offset, int limit) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id, date_created FROM guilds WHERE name LIKE ? ORDER BY date_created DESC, id DESC LIMIT ?, ?")) {
                statement.setString(1, like(query));
                statement.setInt(2, Math.max(0, offset));
                statement.setInt(3, Math.max(0, limit));
                return ranked(statement);
            }
        });
    }

    @Override
    public int countNewest(String query) throws SQLException {
        return this.read(connection -> {
            try (PreparedStatement statement =
                    connection.prepareStatement("SELECT COUNT(*) FROM guilds WHERE name LIKE ?")) {
                statement.setString(1, like(query));
                return single(statement);
            }
        });
    }

    private static String like(String query) {
        return "%" + SqlLikeEscaper.escape(query == null ? "" : query) + "%";
    }

    private static int single(PreparedStatement statement) throws SQLException {
        try (ResultSet set = statement.executeQuery()) {
            return set.next() ? set.getInt(1) : 0;
        }
    }

    private static List<Ranked> ranked(PreparedStatement statement) throws SQLException {
        List<Ranked> ranked = new ArrayList<>();
        try (ResultSet set = statement.executeQuery()) {
            while (set.next()) ranked.add(new Ranked(set.getInt(1), set.getInt(2)));
        }
        return ranked;
    }

    /** The user's lowest level in the group (owner 0 .. blocked 4), or -1 without a row. */
    private static int level(Connection connection, int guildId, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT level_id FROM guilds_members WHERE guild_id = ? AND user_id = ? ORDER BY level_id ASC LIMIT 1"
                        + " FOR UPDATE")) {
            statement.setInt(1, guildId);
            statement.setInt(2, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : -1;
            }
        }
    }

    private static int membershipsOf(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(id) FROM guilds_members WHERE user_id = ? AND level_id < ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, GuildRank.REQUESTED.type);
            return single(statement);
        }
    }

    private static int membersOf(Connection connection, int guildId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(id) FROM guilds_members WHERE guild_id = ? AND level_id < ?")) {
            statement.setInt(1, guildId);
            statement.setInt(2, GuildRank.REQUESTED.type);
            return single(statement);
        }
    }

    private static GroupInvitation byId(Connection connection, int invitationId, boolean lock) throws SQLException {
        List<GroupInvitation> found = list(
                connection,
                "SELECT " + COLUMNS + " FROM group_invitations i WHERE i.id = ?" + (lock ? " FOR UPDATE" : ""),
                invitationId);
        return found.isEmpty() ? null : found.getFirst();
    }

    private static GroupInvitation pendingFor(Connection connection, int guildId, int userId, boolean lock)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("SELECT " + COLUMNS
                + " FROM group_invitations i WHERE i.guild_id = ? AND i.user_id = ?" + (lock ? " FOR UPDATE" : ""))) {
            statement.setInt(1, guildId);
            statement.setInt(2, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? invitation(set, "") : null;
            }
        }
    }

    private static void deleteById(Connection connection, int invitationId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("DELETE FROM group_invitations WHERE id = ?")) {
            statement.setInt(1, invitationId);
            statement.executeUpdate();
        }
    }

    private static List<GroupInvitation> list(Connection connection, String sql, int id) throws SQLException {
        List<GroupInvitation> invitations = new ArrayList<>();
        boolean named = sql.contains("inviter_name");
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, id);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) invitations.add(invitation(set, named ? set.getString("inviter_name") : ""));
            }
        }
        return invitations;
    }

    private static GroupInvitation invitation(ResultSet set, String inviterName) throws SQLException {
        int inviterId = set.getInt("inviter_id");
        return new GroupInvitation(
                set.getInt("id"),
                set.getInt("guild_id"),
                set.getInt("user_id"),
                inviterId,
                set.getInt("room_id"),
                set.getInt("created_at"),
                inviterId == 0 ? "" : inviterName);
    }
}
