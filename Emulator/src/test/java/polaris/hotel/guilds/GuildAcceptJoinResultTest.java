package polaris.hotel.guilds;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;
import polaris.hotel.gameclients.GameClient;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.guilds.GuildAcceptMemberErrorComposer;
import polaris.messages.outgoing.guilds.GuildJoinErrorComposer;

/** Accepting a request counts a new member only when the request row was really promoted. */
class GuildAcceptJoinResultTest {

    private static boolean accept(int promotedRows) throws Exception {
        return accept(promotedRows, mock(GameClient.class), 0, false);
    }

    private static boolean accept(int promotedRows, GameClient client, int memberGroups, boolean memberHasClub)
            throws Exception {
        GuildManager manager = mock(GuildManager.class, CALLS_REAL_METHODS);
        Guild guild = mock(Guild.class);
        when(guild.getId()).thenReturn(8);

        ResultSet counts = mock(ResultSet.class);
        when(counts.next()).thenReturn(true);
        when(counts.getInt(1)).thenReturn(memberGroups);
        PreparedStatement count = mock(PreparedStatement.class);
        when(count.executeQuery()).thenReturn(counts);
        PreparedStatement promote = mock(PreparedStatement.class);
        when(promote.executeUpdate()).thenReturn(promotedRows);
        Connection connection = mock(Connection.class);
        when(connection.prepareStatement(anyString())).thenReturn(count);
        when(connection.prepareStatement(contains("UPDATE guilds_members"))).thenReturn(promote);
        ResultSet club = mock(ResultSet.class);
        when(club.next()).thenReturn(memberHasClub);
        PreparedStatement clubQuery = mock(PreparedStatement.class);
        when(clubQuery.executeQuery()).thenReturn(club);
        when(connection.prepareStatement(contains("users_subscriptions"))).thenReturn(clubQuery);
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        when(database.getDataSource().getConnection()).thenReturn(connection);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            return manager.tryJoinGuild(guild, client, 42, true);
        }
    }

    @Test
    void aPromotedRequestIsAJoin() throws Exception {
        assertTrue(accept(1));
    }

    @Test
    void aRequestThatIsAlreadyGoneIsNotAJoin() throws Exception {
        assertFalse(accept(0));
    }

    @Test
    void aRequestThatIsAlreadyGoneTellsTheAdmin() throws Exception {
        GameClient client = mock(GameClient.class);

        assertFalse(accept(0, client, 0, false));

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client).sendResponse(sent.capture());
        assertTrue(sent.getValue() instanceof GuildAcceptMemberErrorComposer);
    }

    @Test
    void aPromotedRequestSendsNoError() throws Exception {
        GameClient client = mock(GameClient.class);

        assertTrue(accept(1, client, 0, false));

        verify(client, never()).sendResponse(org.mockito.ArgumentMatchers.any(MessageComposer.class));
    }

    @Test
    void aMemberAtTheGroupLimitGetsTheClubOrNonClubText() throws Exception {
        assertEquals(GuildJoinErrorComposer.MEMBER_FAIL_JOIN_LIMIT_EXCEED_HC, limitCode(true));
        assertEquals(GuildJoinErrorComposer.MEMBER_FAIL_JOIN_LIMIT_EXCEED_NON_HC, limitCode(false));
    }

    private static int limitCode(boolean memberHasClub) throws Exception {
        GameClient client = mock(GameClient.class);

        assertFalse(accept(1, client, 100, memberHasClub));

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(client).sendResponse(sent.capture());
        return ((GuildJoinErrorComposer) sent.getValue()).getCode();
    }
}
