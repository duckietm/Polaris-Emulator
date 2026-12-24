package polaris.messages.incoming.guilds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.guilds.Guild;
import polaris.hotel.guilds.GuildDetailsNotice;
import polaris.hotel.guilds.GuildManager;
import polaris.hotel.guilds.invitations.GroupInvitationStore;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.ServerMessage;

/** The group limit for a created group, the details notice, and the answer to a request that is already gone. */
class GuildSettingsParityTest {
    private static final Path GUILDS = Path.of("src/main/java/polaris/messages/incoming/guilds");

    private static boolean mayCreate(int groups) throws Exception {
        ResultSet set = mock(ResultSet.class);
        when(set.next()).thenReturn(true, false);
        when(set.getInt(1)).thenReturn(groups);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(set);
        polaris.database.Database database = mock(polaris.database.Database.class, RETURNS_DEEP_STUBS);
        when(database.getDataSource().getConnection().prepareStatement(anyString()))
                .thenReturn(statement);
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            return mock(GuildManager.class, CALLS_REAL_METHODS).mayCreateGuild(42);
        }
    }

    @Test
    void aCreatedGroupCountsTowardsTheGroupLimit() throws Exception {
        assertTrue(mayCreate(GroupInvitationStore.MAX_MEMBERSHIPS - 1));
        assertFalse(mayCreate(GroupInvitationStore.MAX_MEMBERSHIPS));

        String buy = Files.readString(GUILDS.resolve("RequestGuildBuyEvent.java"));
        int check = buy.indexOf("mayCreateGuild(");
        assertTrue(check > 0 && check < buy.indexOf("tryTakeCredits("), "refused before the price is taken");
    }

    @Test
    void aGroupHoldsTwentyFiveThousandMembers() {
        assertEquals(50_000, GroupInvitationStore.MAX_MEMBERS);
    }

    private static User user(boolean member, int roomId) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserStats().hasGuild(12)).thenReturn(member);
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(roomId);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(room);
        return user;
    }

    @Test
    void theDetailsNoticeGoesToTheMembersAndTheHomeRoom() {
        User member = user(true, 7);
        User visitor = user(false, 300);
        User stranger = user(false, 7);
        ConcurrentHashMap<Integer, User> online = new ConcurrentHashMap<>();
        for (User user : List.of(member, visitor, stranger)) online.put(online.size() + 1, user);
        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        when(environment.getUserManager().getOnlineUsers()).thenReturn(online);
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(12);
        when(guild.getRoomId()).thenReturn(300);

        GuildDetailsNotice.send(environment, guild);

        verify(member.getClient()).sendResponse(any(ServerMessage.class));
        verify(visitor.getClient()).sendResponse(any(ServerMessage.class));
        verify(stranger.getClient(), never()).sendResponse(any(ServerMessage.class));
    }

    @Test
    void everyGroupChangeSendsTheNotice() throws Exception {
        for (String handler : List.of("NameDesc", "Badge", "Colors", "Settings")) {
            String source = Files.readString(GUILDS.resolve("GuildChange" + handler + "Event.java"));
            assertTrue(source.contains("GuildDetailsNotice.send(environment, guild);"), handler);
        }
    }

    @Test
    void aRequestAlreadyGoneRefreshesTheList() throws Exception {
        String decline = Files.readString(GUILDS.resolve("GuildDeclineMembershipEvent.java"))
                .replaceAll("\\s+", " ");

        assertTrue(
                decline.contains(
                        "GuildRank.REQUESTED.type) { this.client.sendResponse(new GuildRefreshMembersListComposer(guild)); return;"));
    }
}
