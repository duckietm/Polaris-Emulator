package polaris.hotel.messenger;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;

/** Accepting takes the request and writes the friendship together, or does neither. */
class MessengerAcceptTransactionTest {

    private static boolean accept(Connection connection) {
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        try {
            when(database.getDataSource().getConnection()).thenReturn(connection);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            return Messenger.writeAcceptedFriendship(1, 2, 100);
        }
    }

    private static Connection connection(int requestRows, boolean insertFails) throws SQLException {
        Connection connection = mock(Connection.class);
        when(connection.getAutoCommit()).thenReturn(true);
        PreparedStatement delete = mock(PreparedStatement.class);
        when(delete.executeUpdate()).thenReturn(requestRows);
        when(connection.prepareStatement(anyString())).thenReturn(delete);
        PreparedStatement insert = mock(PreparedStatement.class);
        if (insertFails) when(insert.execute()).thenThrow(new SQLException("down"));
        when(connection.prepareStatement(contains("INSERT IGNORE INTO messenger_friendships")))
                .thenReturn(insert);
        return connection;
    }

    @Test
    void anAcceptedRequestIsCommitted() throws Exception {
        Connection connection = connection(1, false);

        assertTrue(accept(connection));
        verify(connection).commit();
        verify(connection).setAutoCommit(true);
    }

    @Test
    void aFailedFriendshipWriteKeepsTheRequest() throws Exception {
        Connection connection = connection(1, true);

        assertFalse(accept(connection));
        verify(connection).rollback();
        verify(connection, never()).commit();
    }

    @Test
    void withoutTheIncomingRequestNothingIsWritten() throws Exception {
        Connection connection = connection(0, false);

        assertFalse(accept(connection));
        verify(connection).rollback();
        verify(connection, never()).prepareStatement(contains("INSERT IGNORE INTO messenger_friendships"));
    }
}
