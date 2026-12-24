package polaris.hotel.guilds.invitations;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import polaris.hotel.guilds.GuildRank;

/** {@link GroupInvitationStore} in memory, with the same rules as the database one. */
final class InMemoryGroupInvitationStore implements GroupInvitationStore {
    final Map<Integer, GroupInvitation> invitations = new LinkedHashMap<>();
    /** guildId -> userId -> level. */
    final Map<Integer, Map<Integer, Integer>> levels = new HashMap<>();

    /** guildId -> when the user joined it. */
    final Map<Integer, Integer> joinedAt = new HashMap<>();

    final Map<Integer, Integer> modes = new HashMap<>();
    /** "user:friend" -> relation. */
    final Map<String, Integer> relations = new HashMap<>();

    final Map<Integer, String> names = new HashMap<>();
    boolean blocked;
    boolean failing;
    int membershipsOverride = -1;
    private int nextId = 1;

    void level(int guildId, int userId, int level) {
        this.levels.computeIfAbsent(guildId, _ -> new HashMap<>()).put(userId, level);
    }

    Integer levelOf(int guildId, int userId) {
        return this.levels.getOrDefault(guildId, Map.of()).get(userId);
    }

    private void check() throws SQLException {
        if (this.failing) throw new SQLException("down");
    }

    private int memberships(int userId, boolean real) {
        if (this.membershipsOverride >= 0) return this.membershipsOverride;
        int count = 0;
        for (Map<Integer, Integer> members : this.levels.values()) {
            Integer level = members.get(userId);
            if (level != null && (!real || level < GuildRank.REQUESTED.type)) count++;
        }
        return count;
    }

    private GroupInvitation pending(int guildId, int userId) {
        return this.invitations.values().stream()
                .filter(i -> i.guildId() == guildId && i.userId() == userId)
                .findFirst()
                .orElse(null);
    }

    @Override
    public Created create(int guildId, int userId, int inviterId, int roomId, int now) throws SQLException {
        this.check();
        Integer level = this.levelOf(guildId, userId);
        if (level != null && level < GuildRank.REQUESTED.type)
            return new Created(GroupInvitationResults.ALREADY_MEMBER, null);
        if (level != null && level == GuildRank.DELETED.type)
            return new Created(GroupInvitationResults.GROUP_GONE, null);
        GroupInvitation pending = this.pending(guildId, userId);
        if (pending != null) {
            GroupInvitation refreshed = new GroupInvitation(pending.id(), guildId, userId, inviterId, roomId, now, "");
            this.invitations.put(pending.id(), refreshed);
            return new Created(GroupInvitationResults.ALREADY_INVITED, refreshed);
        }
        if (this.memberships(userId, true) >= MAX_MEMBERSHIPS)
            return new Created(GroupInvitationResults.MEMBERSHIP_LIMIT, null);
        GroupInvitation invitation = new GroupInvitation(this.nextId++, guildId, userId, inviterId, roomId, now, "");
        this.invitations.put(invitation.id(), invitation);
        return new Created(GroupInvitationResults.OK, invitation);
    }

    @Override
    public Accepted accept(int invitationId, int userId, int now) throws SQLException {
        this.check();
        GroupInvitation invitation = this.invitations.get(invitationId);
        if (invitation == null || invitation.userId() != userId)
            return new Accepted(GroupInvitationResults.INVITATION_GONE, false);
        Integer level = this.levelOf(invitation.guildId(), userId);
        if (level != null && level < GuildRank.REQUESTED.type) {
            this.invitations.remove(invitationId);
            return new Accepted(GroupInvitationResults.ALREADY_MEMBER, false);
        }
        if (this.memberships(userId, true) >= MAX_MEMBERSHIPS)
            return new Accepted(GroupInvitationResults.MEMBERSHIP_LIMIT, false);
        this.level(invitation.guildId(), userId, GuildRank.MEMBER.type);
        this.invitations.remove(invitationId);
        return new Accepted(GroupInvitationResults.OK, level != null && level == GuildRank.REQUESTED.type);
    }

    @Override
    public GroupInvitation find(int invitationId) throws SQLException {
        this.check();
        return this.invitations.get(invitationId);
    }

    @Override
    public GroupInvitation delete(int invitationId) throws SQLException {
        this.check();
        return this.invitations.remove(invitationId);
    }

    @Override
    public GroupInvitation deleteFor(int guildId, int userId) throws SQLException {
        this.check();
        GroupInvitation pending = this.pending(guildId, userId);
        if (pending != null) this.invitations.remove(pending.id());
        return pending;
    }

    @Override
    public List<GroupInvitation> deleteAllFor(int userId) throws SQLException {
        this.check();
        List<GroupInvitation> gone = this.forUser(userId);
        gone.forEach(i -> this.invitations.remove(i.id()));
        return gone;
    }

    @Override
    public List<GroupInvitation> forUser(int userId) throws SQLException {
        this.check();
        List<GroupInvitation> list = new ArrayList<>();
        for (GroupInvitation i : this.invitations.values()) {
            if (i.userId() == userId) {
                list.add(new GroupInvitation(
                        i.id(),
                        i.guildId(),
                        i.userId(),
                        i.inviterId(),
                        i.roomId(),
                        i.createdAt(),
                        i.inviterId() == 0 ? "" : this.names.getOrDefault(i.inviterId(), "")));
            }
        }
        list.sort(Comparator.comparingInt(GroupInvitation::id).reversed());
        return list;
    }

    @Override
    public List<GroupInvitation> forGuild(int guildId) throws SQLException {
        this.check();
        return this.invitations.values().stream()
                .filter(i -> i.guildId() == guildId)
                .toList();
    }

    @Override
    public List<InvitedMember> invitedMembers(int guildId, String query, int offset, int limit) throws SQLException {
        return this.forGuild(guildId).stream()
                .skip(offset)
                .limit(limit)
                .map(i -> new InvitedMember(i, this.names.getOrDefault(i.userId(), ""), "hd-180"))
                .toList();
    }

    @Override
    public int countInvitedMembers(int guildId, String query) throws SQLException {
        return this.forGuild(guildId).size();
    }

    @Override
    public int count(int userId) throws SQLException {
        this.check();
        return (int) this.invitations.values().stream()
                .filter(i -> i.userId() == userId)
                .count();
    }

    @Override
    public int inviteMode(int userId) throws SQLException {
        this.check();
        return this.modes.getOrDefault(userId, 0);
    }

    @Override
    public void saveInviteMode(int userId, int mode) throws SQLException {
        this.check();
        this.modes.put(userId, mode);
    }

    @Override
    public int relation(int userId, int friendId) throws SQLException {
        this.check();
        return this.relations.getOrDefault(userId + ":" + friendId, -1);
    }

    @Override
    public boolean blockedEitherWay(int userId, int otherId) throws SQLException {
        this.check();
        return this.blocked;
    }

    @Override
    public List<Membership> memberships(int userId) throws SQLException {
        this.check();
        List<Membership> list = new ArrayList<>();
        this.levels.forEach((guildId, members) -> {
            Integer level = members.get(userId);
            if (level != null && level < GuildRank.REQUESTED.type)
                list.add(new Membership(guildId, level, this.joinedAt.getOrDefault(guildId, 0)));
        });
        list.sort(Comparator.comparingInt(Membership::guildId));
        return list;
    }

    @Override
    public List<Ranked> trending(String query, int since, int offset, int limit) {
        return List.of(new Ranked(12, 7));
    }

    @Override
    public int countTrending(String query, int since) {
        return 1;
    }

    @Override
    public List<Ranked> newest(String query, int offset, int limit) {
        return List.of(new Ranked(12, 0));
    }

    @Override
    public int countNewest(String query) {
        return 1;
    }
}
