package polaris.hotel.guilds.invitations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildMember;
import polaris.hotel.guilds.GuildRank;
import polaris.hotel.guilds.GuildState;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.MessageComposer;

class GroupInvitationManagerTest {
    private static final int GUILD = 12;
    private static final int OWNER = 5;
    private static final int ADMIN = 6;
    private static final int TARGET = 42;
    private static final int ROOM = 300;

    private final InMemoryGroupInvitationStore store = new InMemoryGroupInvitationStore();
    private final Map<Integer, User> online = new HashMap<>();
    private final Map<Integer, Guild> guilds = new HashMap<>();
    private final List<User> joined = new ArrayList<>();
    private long nanos = 1_000_000_000_000L;
    private boolean mayJoin = true;
    private GroupInvitationManager manager;
    private Guild guild;

    private final GroupInvitationManager.Hotel hotel = new GroupInvitationManager.Hotel() {
        @Override
        public User onlineUser(int userId) {
            return online.get(userId);
        }

        @Override
        public Guild guild(int guildId) {
            return guilds.get(guildId);
        }

        @Override
        public GuildMember member(int guildId, int userId) {
            Integer level = store.levelOf(guildId, userId);
            return level == null ? null : new GuildMember(userId, "u" + userId, "", 0, level);
        }

        @Override
        public int now() {
            return 1_700_000_000;
        }

        @Override
        public long nanos() {
            return nanos;
        }

        @Override
        public void async(Runnable task) {
            task.run();
        }

        @Override
        public boolean mayJoin(Guild guild, User user) {
            return mayJoin;
        }

        @Override
        public void joined(Guild guild, User user) {
            joined.add(user);
        }
    };

    @BeforeEach
    void setUp() throws Exception {
        this.guild = guild(GUILD, GuildState.OPEN);
        this.store.level(GUILD, OWNER, GuildRank.OWNER.type);
        this.store.level(GUILD, ADMIN, GuildRank.ADMIN.type);
        this.manager = new GroupInvitationManager(this.store, this.hotel);
    }

    private Guild guild(int id, GuildState state) {
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(id);
        when(guild.getOwnerId()).thenReturn(OWNER);
        when(guild.getName()).thenReturn("Builders " + id);
        when(guild.getDescription()).thenReturn("We build");
        when(guild.getBadge()).thenReturn("b0503");
        when(guild.getMemberCount()).thenReturn(2);
        when(guild.getRoomId()).thenReturn(ROOM);
        when(guild.getState()).thenReturn(state);
        this.guilds.put(id, guild);
        return guild;
    }

    private User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        when(user.getUserInfo().getUsername()).thenReturn("user" + id);
        when(user.getUserStats().hasGuild(any(Integer.class))).thenReturn(false);
        when(user.getUserStats().userBlocked(any(Integer.class))).thenReturn(false);
        when(user.hasPermission(anyString())).thenReturn(false);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        this.online.put(id, user);
        return user;
    }

    private static List<ByteBuf> sent(User user) {
        ArgumentCaptor<MessageComposer> captor = ArgumentCaptor.forClass(MessageComposer.class);
        verify(user.getClient(), atLeast(0)).sendResponse(captor.capture());
        List<ByteBuf> packets = new ArrayList<>();
        for (MessageComposer composer : captor.getAllValues()) {
            ByteBuf buffer = composer.compose().get();
            buffer.skipBytes(4);
            packets.add(buffer);
        }
        return packets;
    }

    private static ByteBuf last(User user, int header) {
        ByteBuf found = null;
        for (ByteBuf packet : sent(user)) {
            if (packet.getShort(packet.readerIndex()) == header) found = packet;
        }
        assertNotNull(found, "no packet " + header);
        found.skipBytes(2);
        return found;
    }

    private static String string(ByteBuf in) {
        byte[] bytes = new byte[in.readUnsignedShort()];
        in.readBytes(bytes);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    private static void skipSummary(ByteBuf in, int role) {
        assertEquals(GUILD, in.readInt());
        assertEquals("Builders 12", string(in));
        assertEquals("We build", string(in));
        assertEquals("b0503", string(in));
        assertEquals(2, in.readInt());
        assertEquals(role, in.readInt());
        assertEquals(ROOM, in.readInt());
    }

    @Test
    void wiredInvitesSkipOwnerAndMembersAndTellTheInvitee() throws Exception {
        User owner = this.user(OWNER);
        User member = this.user(7);
        when(member.getUserStats().hasGuild(GUILD)).thenReturn(true);
        User target = this.user(TARGET);
        Runnable onLimit = mock(Runnable.class);

        this.manager.inviteByWired(this.guild, List.of(owner, member, target, target), ROOM, onLimit);

        assertEquals(1, this.store.invitations.size());
        GroupInvitation invitation = this.store.invitations.values().iterator().next();
        assertEquals(0, invitation.inviterId());
        assertEquals(ROOM, invitation.roomId());
        verify(onLimit, never()).run();
        verify(owner.getClient(), never()).sendResponse(any(MessageComposer.class));

        ByteBuf in = last(target, 1022);
        assertEquals(0, in.readInt());
        assertEquals(invitation.id(), in.readInt());
        assertEquals(GUILD, in.readInt());
        assertEquals(1, in.readInt());
        assertEquals(ROOM, in.readInt());
        skipSummary(in, 0);
        assertEquals(0, in.readInt());
        assertEquals("", string(in));
        assertFalse(in.isReadable());
    }

    @Test
    void wiredStopsAtTheLimitAndSaysSoOnce() throws Exception {
        User target = this.user(TARGET);
        Runnable onLimit = mock(Runnable.class);

        for (int i = 0; i < GroupInvitationThrottle.PER_WIRED; i++) {
            this.manager.inviteByWired(this.guild(100 + i, GuildState.OPEN), List.of(target), ROOM, onLimit);
        }
        assertEquals(GroupInvitationThrottle.PER_WIRED, this.store.invitations.size());
        verify(onLimit, never()).run();

        Guild next = this.guild(200, GuildState.OPEN);
        this.manager.inviteByWired(next, List.of(target), ROOM, onLimit);
        assertEquals(GroupInvitationThrottle.PER_WIRED, this.store.invitations.size());
        verify(onLimit).run();

        this.manager.inviteByWired(next, List.of(target), ROOM + 1, onLimit);
        this.nanos += GroupInvitationThrottle.WIRED_WINDOW_NS;
        this.manager.inviteByWired(this.guild(201, GuildState.OPEN), List.of(target), ROOM, onLimit);
        assertEquals(GroupInvitationThrottle.PER_WIRED + 2, this.store.invitations.size());
        verify(onLimit).run();
    }

    @Test
    void wiredIgnoresTheSettingAndSkipsAPendingInvitation() throws Exception {
        User target = this.user(TARGET);
        this.store.modes.put(TARGET, GroupInvitationManager.MODE_NOBODY);
        this.manager.inviteByWired(this.guild, List.of(target), ROOM, null);
        assertEquals(1, this.store.invitations.size());

        this.nanos += GroupInvitationThrottle.TARGET_WINDOW_NS;
        this.manager.inviteByWired(this.guild, List.of(target), ROOM + 1, null);
        assertEquals(1, this.store.invitations.size(), "one pending invitation per group and user");
        assertEquals(ROOM, this.store.invitations.values().iterator().next().roomId());
    }

    @Test
    void acceptingJoinsTheGroupLikeAJoin() throws Exception {
        User target = this.user(TARGET);
        this.store.level(GUILD, TARGET, GuildRank.REQUESTED.type);
        int id = this.store.create(GUILD, TARGET, 0, ROOM, 1).invitation().id();

        this.manager.respond(target, id, 0);

        assertEquals(GuildRank.MEMBER.type, this.store.levelOf(GUILD, TARGET));
        assertTrue(this.store.invitations.isEmpty());
        verify(this.guild).increaseMemberCount();
        verify(this.guild).decreaseRequestCount();
        verify(target.getUserStats()).addGuild(GUILD);
        assertEquals(List.of(target), this.joined);

        ByteBuf in = last(target, 2354);
        assertEquals(id, in.readInt());
        assertEquals(GUILD, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(0, in.readInt());
        assertFalse(in.readBoolean());
        assertTrue(in.readBoolean());
        assertEquals(0, in.readInt());
        assertTrue(in.readBoolean());
        skipSummary(in, 1);
        assertFalse(in.isReadable());
    }

    @Test
    void anAcceptOverTheLimitKeepsTheInvitation() throws Exception {
        User target = this.user(TARGET);
        int id = this.store.create(GUILD, TARGET, 0, ROOM, 1).invitation().id();
        this.store.membershipsOverride = GroupInvitationStore.MAX_MEMBERSHIPS;

        this.manager.respond(target, id, 0);

        assertEquals(1, this.store.count(TARGET));
        assertTrue(this.joined.isEmpty());
        ByteBuf in = last(target, 2354);
        in.skipBytes(12);
        assertEquals(GroupInvitationResults.MEMBERSHIP_LIMIT, in.readInt());
        assertTrue(in.readBoolean());
    }

    @Test
    void aPluginThatRefusesTheJoinKeepsTheInvitation() throws Exception {
        User target = this.user(TARGET);
        int id = this.store.create(GUILD, TARGET, 0, ROOM, 1).invitation().id();
        this.mayJoin = false;

        this.manager.respond(target, id, 0);

        assertEquals(1, this.store.count(TARGET));
        assertNull(this.store.levelOf(GUILD, TARGET));
    }

    @Test
    void nobodyAnswersSomeoneElsesInvitation() throws Exception {
        User other = this.user(43);
        int id = this.store.create(GUILD, TARGET, 0, ROOM, 1).invitation().id();

        this.manager.respond(other, id, 0);
        this.manager.respond(other, id, 1);

        assertEquals(1, this.store.count(TARGET));
        ByteBuf in = last(other, 2354);
        in.skipBytes(8);
        assertEquals(1, in.readInt());
        assertEquals(GroupInvitationResults.INVITATION_GONE, in.readInt());
    }

    @Test
    void rejectingAndRejectingAllDeleteAndCount() throws Exception {
        User target = this.user(TARGET);
        int first = this.store.create(GUILD, TARGET, 0, ROOM, 1).invitation().id();
        this.guild(13, GuildState.OPEN);
        this.store.create(13, TARGET, 0, ROOM, 1);

        this.manager.respond(target, first, 1);
        assertEquals(1, this.store.count(TARGET));
        ByteBuf in = last(target, 2354);
        assertEquals(first, in.readInt());
        assertEquals(GUILD, in.readInt());
        assertEquals(1, in.readInt());
        assertEquals(0, in.readInt());
        assertFalse(in.readBoolean());
        assertTrue(in.readBoolean());
        assertEquals(1, in.readInt());

        this.manager.rejectAll(target);
        assertEquals(0, this.store.count(TARGET));
        in = last(target, 2354);
        assertEquals(0, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(3, in.readInt());
        assertEquals(0, in.readInt());
    }

    @Test
    void friendInvitesFollowTheRules() throws Exception {
        User owner = this.user(OWNER);
        this.user(TARGET);
        when(owner.getMessenger().getFriend(TARGET)).thenReturn(null);
        assertEquals(GroupInvitationResults.FRIENDS_ONLY, this.manager.inviteFriend(owner, GUILD, TARGET));

        User owner2 = this.user(OWNER);
        this.store.relations.put(TARGET + ":" + OWNER, 0);
        this.store.modes.put(TARGET, GroupInvitationManager.MODE_RELATIONSHIP);
        assertEquals(GroupInvitationResults.SETTINGS_REFUSE, this.manager.inviteFriend(owner2, GUILD, TARGET));
        this.store.relations.put(TARGET + ":" + OWNER, 1);
        assertEquals(GroupInvitationResults.OK, this.manager.inviteFriend(owner2, GUILD, TARGET));

        ByteBuf in = last(owner2, 2326);
        assertEquals(GUILD, in.readInt());
        assertEquals(TARGET, in.readInt());
        assertEquals(0, in.readInt());
        assertFalse(in.isReadable());

        ByteBuf added = last(this.online.get(TARGET), 1022);
        added.skipBytes(16 + 4);
        skipSummary(added, 0);
        assertEquals(OWNER, added.readInt());
        assertEquals("user5", string(added));

        assertEquals(
                GroupInvitationResults.TOO_MANY,
                this.manager.inviteFriend(owner2, GUILD, TARGET),
                "the same group is not offered twice within 30 s");
        this.nanos += GroupInvitationThrottle.TARGET_WINDOW_NS;
        assertEquals(GroupInvitationResults.ALREADY_INVITED, this.manager.inviteFriend(owner2, GUILD, TARGET));
    }

    @Test
    void onlyOwnersAndAdminsInviteAndOnlyTheOwnerInAPrivateGroup() throws Exception {
        User admin = this.user(ADMIN);
        User stranger = this.user(77);
        this.user(TARGET);
        assertEquals(GroupInvitationResults.NO_PERMISSION, this.manager.inviteFriend(stranger, GUILD, TARGET));
        assertEquals(GroupInvitationResults.OK, this.manager.inviteFriend(admin, GUILD, TARGET));

        this.guild(14, GuildState.CLOSED);
        this.store.level(14, ADMIN, GuildRank.ADMIN.type);
        assertEquals(GroupInvitationResults.OWNER_ONLY, this.manager.inviteFriend(admin, 14, TARGET));
        assertEquals(GroupInvitationResults.GROUP_GONE, this.manager.inviteFriend(admin, 99, TARGET));
    }

    @Test
    void anAdminInvitesInAPrivateGroupThatAllowsIt() throws Exception {
        User admin = this.user(ADMIN);
        this.user(TARGET);
        Guild closed = this.guild(14, GuildState.CLOSED);
        this.store.level(14, ADMIN, GuildRank.ADMIN.type);
        assertTrue(GroupInvitationManager.ownerOnly(closed));
        assertTrue(GroupInvitationManager.ownerOnlyFor(admin, closed));
        assertFalse(GroupInvitationManager.ownerOnlyFor(this.user(OWNER), closed));

        when(closed.allowsPrivateInvitations()).thenReturn(true);

        assertFalse(GroupInvitationManager.ownerOnly(closed));
        assertFalse(GroupInvitationManager.ownerOnly(this.guild), "an open group is never the owner's alone");
        assertEquals(GroupInvitationResults.OK, this.manager.inviteFriend(admin, 14, TARGET));
    }

    @Test
    void theUsersOwnListsComeInTheChosenOrder() throws Exception {
        User owner = this.user(OWNER);
        this.sortable(20, "beta", 300, 5);
        this.sortable(21, "Alpha", 100, 9);
        this.sortable(22, "gamma", 200, 7);
        this.store.levels.remove(GUILD);

        assertEquals(List.of(20, 21, 22), this.listed(owner, GroupListOrder.UNSORTED));
        assertEquals(List.of(21, 20, 22), this.listed(owner, GroupListOrder.NAME_ASCENDING));
        assertEquals(List.of(22, 20, 21), this.listed(owner, GroupListOrder.NAME_DESCENDING));
        assertEquals(List.of(21, 22, 20), this.listed(owner, GroupListOrder.OLDEST_JOIN));
        assertEquals(List.of(20, 22, 21), this.listed(owner, GroupListOrder.NEWEST_JOIN));
        assertEquals(List.of(21, 22, 20), this.listed(owner, GroupListOrder.MOST_MEMBERS));
        assertEquals(List.of(20, 22, 21), this.listed(owner, GroupListOrder.FEWEST_MEMBERS));
        assertEquals(List.of(20, 21, 22), this.listed(owner, 99), "an unknown order changes nothing");
    }

    private void sortable(int id, String name, int since, int members) {
        Guild group = this.guild(id, GuildState.OPEN);
        when(group.getName()).thenReturn(name);
        when(group.getMemberCount()).thenReturn(members);
        this.store.level(id, OWNER, GuildRank.OWNER.type);
        this.store.joinedAt.put(id, since);
    }

    private List<Integer> listed(User user, int order) {
        this.manager.sendGroupList(user, 1, GroupListEntry.LIST_ALL, 0, "", order);
        ByteBuf in = last(user, 9501);
        in.skipBytes(20);
        assertEquals("", string(in));
        in.skipBytes(4);
        List<Integer> ids = new ArrayList<>();
        for (int left = in.readInt(); left > 0; left--) {
            ids.add(in.readInt());
            string(in);
            string(in);
            string(in);
            in.skipBytes(12);
        }
        return ids;
    }

    @Test
    void blockedNobodyAndMembersAreRefused() throws Exception {
        User owner = this.user(OWNER);
        this.user(TARGET);
        this.store.blocked = true;
        assertEquals(GroupInvitationResults.BLOCKED, this.manager.inviteFriend(owner, GUILD, TARGET));
        this.store.blocked = false;
        this.store.modes.put(TARGET, GroupInvitationManager.MODE_NOBODY);
        assertEquals(GroupInvitationResults.SETTINGS_REFUSE, this.manager.inviteFriend(owner, GUILD, TARGET));
        this.store.modes.put(TARGET, GroupInvitationManager.MODE_FRIENDS);
        this.store.level(GUILD, TARGET, GuildRank.MEMBER.type);
        assertEquals(GroupInvitationResults.ALREADY_MEMBER, this.manager.inviteFriend(owner, GUILD, TARGET));
        this.store.failing = true;
        this.store.level(GUILD, TARGET, -1);
        assertEquals(GroupInvitationResults.TRY_AGAIN, this.manager.inviteFriend(owner, GUILD, TARGET));
    }

    @Test
    void roomInvitesUseTheRoomsGroupAndSkipTheSetting() throws Exception {
        User admin = this.user(ADMIN);
        User target = this.user(TARGET);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(ROOM);
        when(room.getGuildId()).thenReturn(GUILD);
        when(room.getUser(TARGET)).thenReturn(target);
        when(admin.getUserInfo().getCurrentRoom()).thenReturn(room);
        this.store.modes.put(TARGET, GroupInvitationManager.MODE_NOBODY);

        assertEquals(GroupInvitationResults.OK, this.manager.inviteRoomUser(admin, TARGET));
        assertEquals(ROOM, this.store.invitations.values().iterator().next().roomId());

        when(room.getGuildId()).thenReturn(0);
        assertEquals(GroupInvitationResults.NOT_IN_THIS_ROOM, this.manager.inviteRoomUser(admin, TARGET));
        ByteBuf in = last(admin, 2326);
        assertEquals(0, in.readInt());
        assertEquals(TARGET, in.readInt());
        assertEquals(GroupInvitationResults.NOT_IN_THIS_ROOM, in.readInt());
    }

    @Test
    void managersCancelAndTheInviteeHears() throws Exception {
        User admin = this.user(ADMIN);
        User stranger = this.user(77);
        User target = this.user(TARGET);
        int id = this.store.create(GUILD, TARGET, ADMIN, 0, 1).invitation().id();

        this.manager.cancel(stranger, GUILD, id);
        assertEquals(1, this.store.count(TARGET));
        this.manager.cancel(admin, 13, id);
        assertEquals(1, this.store.count(TARGET));

        this.manager.cancel(admin, GUILD, id);
        assertEquals(0, this.store.count(TARGET));
        ByteBuf result = last(admin, 2354);
        assertEquals(id, result.readInt());
        assertEquals(GUILD, result.readInt());
        assertEquals(2, result.readInt());
        assertEquals(0, result.readInt());
        assertFalse(result.readBoolean());
        assertFalse(result.readBoolean());
        assertFalse(result.readBoolean());
        assertFalse(result.isReadable());

        ByteBuf removed = last(target, 1022);
        assertEquals(1, removed.readInt());
        assertEquals(id, removed.readInt());
        assertEquals(GUILD, removed.readInt());
        assertEquals(0, removed.readInt());
        assertFalse(removed.isReadable());
    }

    @Test
    void cancelForAndGuildDeletionTellTheInvitee() throws Exception {
        User target = this.user(TARGET);
        assertFalse(this.manager.cancelFor(GUILD, TARGET));
        this.store.create(GUILD, TARGET, 0, ROOM, 1);
        assertTrue(this.manager.cancelFor(GUILD, TARGET));
        assertEquals(0, this.store.count(TARGET));

        this.store.create(GUILD, TARGET, 0, ROOM, 1);
        List<GroupInvitation> pending = this.manager.pendingOfGuild(GUILD);
        assertEquals(1, pending.size());
        this.store.invitations.clear();
        this.manager.removed(pending);
        assertEquals(
                2,
                sent(target).stream()
                        .filter(p -> p.getShort(p.readerIndex()) == 1022)
                        .count());
    }

    @Test
    void theCountIsPushedAndSettingsSaved() throws Exception {
        User target = this.user(TARGET);
        this.store.create(GUILD, TARGET, 0, ROOM, 1);
        this.manager.sendCount(target);
        ByteBuf count = last(target, 1937);
        assertEquals(1, count.readInt());
        assertFalse(count.isReadable());

        this.manager.saveSettings(target, 2);
        assertEquals(2, this.store.inviteMode(TARGET));
        ByteBuf settings = last(target, 3946);
        assertEquals(0, settings.readInt());
        assertEquals(2, settings.readInt());

        this.manager.saveSettings(target, 9);
        settings = last(target, 3946);
        assertEquals(GroupInvitationResults.INVALID_REQUEST, settings.readInt());
        assertEquals(2, settings.readInt(), "a refused save answers the saved mode");
    }

    @Test
    void theInvitationListIsAChunkOfMatchingGroups() throws Exception {
        User target = this.user(TARGET);
        this.store.names.put(ADMIN, "Ada");
        this.store.create(GUILD, TARGET, ADMIN, 0, 1);
        this.guild(13, GuildState.OPEN);
        this.store.create(13, TARGET, 0, ROOM, 1);

        this.manager.sendGroupList(target, 7, 3, 0, "  builders 12 ");

        ByteBuf in = last(target, 9501);
        assertEquals(7, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(3, in.readInt());
        assertEquals(0, in.readInt());
        assertEquals(100, in.readInt());
        assertEquals("builders 12", string(in));
        assertEquals(1, in.readInt());
        assertEquals(1, in.readInt());
        skipSummary(in, 0);
        assertEquals(1, in.readInt());
        assertEquals(ADMIN, in.readInt());
        assertEquals("Ada", string(in));
        assertFalse(in.isReadable());
    }

    @Test
    void theOtherListsCarryTheirRoleAndExtra() throws Exception {
        User owner = this.user(OWNER);
        this.manager.sendGroupList(owner, 1, 1, 0, "");
        ByteBuf in = last(owner, 9501);
        in.skipBytes(20);
        string(in);
        assertEquals(1, in.readInt());
        assertEquals(1, in.readInt());
        skipSummary(in, 3);
        assertFalse(in.isReadable());

        this.manager.sendGroupList(owner, 2, 4, 0, "");
        in = last(owner, 9501);
        in.skipBytes(20);
        string(in);
        in.skipBytes(8);
        skipSummary(in, 3);
        assertEquals(7, in.readInt());

        this.manager.sendGroupList(owner, 3, 9, 0, "");
        in = last(owner, 9501);
        in.skipBytes(4);
        assertEquals(GroupInvitationResults.INVALID_REQUEST, in.readInt());
    }

    @Test
    void aStoreFailureAnswersTryAgain() throws Exception {
        User target = this.user(TARGET);
        this.store.failing = true;
        this.manager.respond(target, 1, 0);
        ByteBuf in = last(target, 2354);
        in.skipBytes(12);
        assertEquals(GroupInvitationResults.TRY_AGAIN, in.readInt());
        assertTrue(in.readBoolean());
    }
}
