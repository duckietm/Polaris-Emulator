package polaris.hotel.guilds.invitations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;

/** The database store's transactions: an accept re-checks under locks and a failure half way changes nothing. */
class JdbcGroupInvitationStoreTest {
    private static PreparedStatement rows(Object... firstRow) throws SQLException {
        ResultSet set = mock(ResultSet.class);
        when(set.next()).thenReturn(firstRow.length > 0, false);
        if (firstRow.length > 0) {
            when(set.getInt("id")).thenReturn(9);
            when(set.getInt("guild_id")).thenReturn(12);
            when(set.getInt("user_id")).thenReturn((Integer) firstRow[0]);
            when(set.getInt("inviter_id")).thenReturn(0);
            when(set.getInt(1)).thenReturn((Integer) firstRow[1]);
        }
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(set);
        return statement;
    }

    private static PreparedStatement count(int value) throws SQLException {
        ResultSet set = mock(ResultSet.class);
        when(set.next()).thenReturn(true);
        when(set.getInt(1)).thenReturn(value);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(set);
        return statement;
    }

    private static JdbcGroupInvitationStore store(Connection connection) throws SQLException {
        DataSource source = mock(DataSource.class);
        when(source.getConnection()).thenReturn(connection);
        return new JdbcGroupInvitationStore(() -> source);
    }

    @Test
    void anAcceptThatFailsToWriteRollsBack() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement1 = count(0);
        when(connection.prepareStatement(anyString())).thenReturn(statement1);
        PreparedStatement invitation = rows(42, 0);
        when(connection.prepareStatement(contains("FROM group_invitations i WHERE i.id = ?")))
                .thenReturn(invitation);
        PreparedStatement noLevel = rows();
        when(connection.prepareStatement(contains("SELECT level_id FROM guilds_members")))
                .thenReturn(noLevel);
        PreparedStatement insert = mock(PreparedStatement.class);
        when(insert.executeUpdate()).thenThrow(new SQLException("locked"));
        when(connection.prepareStatement(contains("INSERT INTO guilds_members")))
                .thenReturn(insert);

        assertThrows(SQLException.class, () -> store(connection).accept(9, 42, 100));

        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void someoneElsesInvitationIsNotAccepted() throws Exception {
        Connection connection = mock(Connection.class);
        PreparedStatement statement2 = count(0);
        when(connection.prepareStatement(anyString())).thenReturn(statement2);
        PreparedStatement other = rows(43, 0);
        when(connection.prepareStatement(contains("FROM group_invitations i WHERE i.id = ?")))
                .thenReturn(other);

        assertEquals(
                GroupInvitationResults.INVITATION_GONE,
                store(connection).accept(9, 42, 100).code());
        verify(connection, never()).prepareStatement(contains("INSERT INTO guilds_members"));
    }

    @Test
    void aMemberIsNotInvitedAndALostRaceIsAlreadyInvited() throws Exception {
        Connection member = mock(Connection.class);
        PreparedStatement statement3 = count(2);
        when(member.prepareStatement(anyString())).thenReturn(statement3);
        assertEquals(
                GroupInvitationResults.ALREADY_MEMBER,
                store(member).create(12, 42, 0, 1, 100).code());

        Connection race = mock(Connection.class);
        PreparedStatement statement4 = rows();
        when(race.prepareStatement(anyString())).thenReturn(statement4);
        PreparedStatement statement5 = count(0);
        when(race.prepareStatement(contains("COUNT(id)"))).thenReturn(statement5);
        PreparedStatement insert = mock(PreparedStatement.class);
        when(insert.executeUpdate()).thenThrow(new SQLIntegrityConstraintViolationException("dup"));
        when(race.prepareStatement(contains("INSERT INTO group_invitations"), anyInt()))
                .thenReturn(insert);

        assertEquals(
                GroupInvitationResults.ALREADY_INVITED,
                store(race).create(12, 42, 0, 1, 100).code());
        verify(race).rollback();
    }
}
