package polaris.messages.rcon;

import com.google.gson.Gson;
import jakarta.validation.constraints.Positive;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserManager;
import polaris.messages.outgoing.guilds.GuildInfoComposer;

/**
 * Makes a user a member (or admin) of a group, online or offline (a CMS game reward), as if a group admin accepted
 * them: a closed or exclusive group lets them in, a pending request is accepted. A user the group blocked stays out,
 * and the hotel's limits hold (100 groups per user, 50000 members per group).
 */
public class GiveGroupMembership extends RCONMessage<GiveGroupMembership.GiveGroupMembershipJSON> {
    private static final Logger LOGGER = LoggerFactory.getLogger(GiveGroupMembership.class);

    static final int MAXIMUM_GROUPS_PER_USER = 100;
    static final int MAXIMUM_MEMBERS_PER_GROUP = 50000;

    /** What the user's row in the group says before the grant. */
    enum Standing {
        NONE,
        REQUESTED,
        MEMBER,
        ADMIN,
        BLOCKED
    }

    public GiveGroupMembership() {
        super(GiveGroupMembershipJSON.class);
    }

    @Override
    public void handle(Gson gson, GiveGroupMembershipJSON json) {
        String validationError = check(json);
        if (validationError != null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = validationError;
            return;
        }

        GameEnvironment environment = Emulator.getGameEnvironment();
        Guild guild = environment.getGuildManager().getGuild(json.group_id);
        if (guild == null) {
            this.status = RCONMessage.STATUS_ERROR;
            this.message = "group not found";
            return;
        }

        if (environment.getUserManager().getUser(json.user_id) == null
                && UserManager.getOfflineUserInfo(json.user_id) == null) {
            this.status = RCONMessage.USER_NOT_FOUND;
            this.message = "user not found";
            return;
        }

        Standing before;
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            before = guild.getOwnerId() == json.user_id ? Standing.ADMIN : standing(connection, guild, json.user_id);
            String refusal = refusal(before, json.admin);
            if (refusal != null) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = refusal;
                return;
            }

            if (before == Standing.NONE || before == Standing.REQUESTED) {
                if (countGroupsOf(connection, json.user_id) >= MAXIMUM_GROUPS_PER_USER) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message = "user is in too many groups";
                    return;
                }

                if (countMembersOf(connection, guild) >= MAXIMUM_MEMBERS_PER_GROUP) {
                    this.status = RCONMessage.STATUS_ERROR;
                    this.message = "group is full";
                    return;
                }
            }

            int rank = json.admin ? GuildRank.ADMIN.type : GuildRank.MEMBER.type;
            if (!write(connection, guild, json.user_id, before, rank, Emulator.getIntUnixTimestamp())) {
                this.status = RCONMessage.STATUS_ERROR;
                this.message = "membership changed meanwhile, try again";
                return;
            }
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not give a group membership over RCON", e);
            this.status = RCONMessage.SYSTEM_ERROR;
            this.message = "failed to give group membership";
            return;
        }

        if (before == Standing.REQUESTED) guild.decreaseRequestCount();
        if (before == Standing.NONE || before == Standing.REQUESTED) guild.increaseMemberCount();
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations != null) invitations.cancelFor(guild.getId(), json.user_id);

        User online = environment.getUserManager().getUser(json.user_id);
        if (online != null) {
            online.getUserStats().addGuild(guild.getId());
            Room room = online.getUserInfo().getCurrentRoom();
            if (online.getClient() != null && room != null && room.getGuildId() == guild.getId()) {
                online.getClient()
                        .sendResponse(new GuildInfoComposer(
                                guild,
                                online.getClient(),
                                false,
                                environment.getGuildManager().getGuildMember(guild.getId(), json.user_id)));
                room.refreshRightsForUser(online);
            }
        }

        this.message = online != null ? "" : "offline";
    }

    /** Why the payload is refused, or null when it may be given (the group is looked up later). */
    static String check(GiveGroupMembershipJSON json) {
        String error = RconGrantGuard.validateUserId(json.user_id);
        if (error != null) {
            return error;
        }

        return json.group_id > 0 ? null : "invalid group";
    }

    /** Why nothing is to be done for a user with this standing, or null when the grant goes ahead. */
    static String refusal(Standing before, boolean admin) {
        return switch (before) {
            case BLOCKED -> "user is blocked from this group";
            case ADMIN -> "already a member";
            case MEMBER -> admin ? null : "already a member";
            case NONE, REQUESTED -> null;
        };
    }

    static Standing standing(int levelId) {
        if (levelId == GuildRank.OWNER.type || levelId == GuildRank.ADMIN.type) return Standing.ADMIN;
        if (levelId == GuildRank.MEMBER.type) return Standing.MEMBER;
        if (levelId == GuildRank.REQUESTED.type) return Standing.REQUESTED;
        return Standing.BLOCKED;
    }

    private static Standing standing(Connection connection, Guild guild, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT level_id FROM guilds_members WHERE guild_id = ? AND user_id = ? ORDER BY level_id ASC LIMIT 1")) {
            statement.setInt(1, guild.getId());
            statement.setInt(2, userId);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? standing(set.getInt(1)) : Standing.NONE;
            }
        }
    }

    /** Writes the new rank; false when the row was not where the standing said (changed meanwhile). */
    private static boolean write(Connection connection, Guild guild, int userId, Standing before, int rank, int now)
            throws SQLException {
        if (before == Standing.NONE) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO guilds_members (guild_id, user_id, member_since, level_id) SELECT ?, ?, ?, ? FROM DUAL"
                            + " WHERE NOT EXISTS (SELECT 1 FROM guilds_members WHERE guild_id = ? AND user_id = ?)")) {
                statement.setInt(1, guild.getId());
                statement.setInt(2, userId);
                statement.setInt(3, now);
                statement.setInt(4, rank);
                statement.setInt(5, guild.getId());
                statement.setInt(6, userId);
                return statement.executeUpdate() == 1;
            }
        }

        int from = before == Standing.REQUESTED ? GuildRank.REQUESTED.type : GuildRank.MEMBER.type;
        try (PreparedStatement statement = connection.prepareStatement("UPDATE guilds_members SET level_id = ?"
                + (before == Standing.REQUESTED ? ", member_since = ?" : "")
                + " WHERE guild_id = ? AND user_id = ? AND level_id = ? LIMIT 1")) {
            int index = 1;
            statement.setInt(index++, rank);
            if (before == Standing.REQUESTED) statement.setInt(index++, now);
            statement.setInt(index++, guild.getId());
            statement.setInt(index++, userId);
            statement.setInt(index, from);
            return statement.executeUpdate() == 1;
        }
    }

    private static int countGroupsOf(Connection connection, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(id) FROM guilds_members WHERE user_id = ? AND level_id < ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, GuildRank.REQUESTED.type);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    private static int countMembersOf(Connection connection, Guild guild) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(id) FROM guilds_members WHERE guild_id = ? AND level_id < ?")) {
            statement.setInt(1, guild.getId());
            statement.setInt(2, GuildRank.REQUESTED.type);
            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt(1) : 0;
            }
        }
    }

    static class GiveGroupMembershipJSON {

        @Positive(message = "invalid user")
        public int user_id = -1;

        @Positive(message = "invalid group")
        public int group_id = -1;

        /** Make them a group admin too (default false); an existing member is promoted. */
        public boolean admin = false;
    }
}
