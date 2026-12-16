package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;

/**
 * Two users confirming "Bob" and "bob" together both passed the name lookup; the in-progress set held the original
 * case while the check looked for lowercase; and the loser kept a duplicate name in memory, with its rooms, groups and
 * the change log rewritten, while the database had refused it.
 */
class ConfirmChangeNameClaimTest {

    private static MockedStatic<Emulator> database(PreparedStatement statement) throws Exception {
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        Connection connection = mock(Connection.class);
        when(database.getDataSource().getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getDatabase).thenReturn(database);
        return emulator;
    }

    @Test
    void theNameIsTheUsersOnceTheDatabaseTakesIt() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeUpdate()).thenReturn(1);

        try (MockedStatic<Emulator> _ = database(statement)) {
            assertTrue(ConfirmChangeNameEvent.claimUsername(7, "Bob"));
        }
    }

    @Test
    void theUsedChangeIsStoredWithTheName() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeUpdate()).thenReturn(1);
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        Connection connection = mock(Connection.class);
        when(database.getDataSource().getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            assertTrue(ConfirmChangeNameEvent.claimUsername(7, "Bob"));
        }

        verify(connection)
                .prepareStatement("UPDATE users_settings SET allow_name_change = '0' WHERE user_id = ? LIMIT 1");
    }

    @Test
    void aFailedAllowanceWriteStillKeepsTheClaimedName() throws Exception {
        PreparedStatement claim = mock(PreparedStatement.class);
        when(claim.executeUpdate()).thenReturn(1);
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        Connection connection = mock(Connection.class);
        when(database.getDataSource().getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenAnswer(invocation -> {
            if (((String) invocation.getArgument(0)).startsWith("UPDATE users_settings"))
                throw new SQLException("down");
            return claim;
        });

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            assertTrue(ConfirmChangeNameEvent.claimUsername(7, "Bob"));
        }
    }

    @Test
    void aNameAnotherUserHoldsIsRefused() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeUpdate()).thenThrow(new SQLIntegrityConstraintViolationException("Duplicate entry"));

        try (MockedStatic<Emulator> _ = database(statement)) {
            assertFalse(ConfirmChangeNameEvent.claimUsername(7, "bob"));
        }
    }

    @Test
    void aDuplicateReportedByStateIsRefusedToo() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeUpdate()).thenThrow(new SQLException("Duplicate entry", "23000"));

        try (MockedStatic<Emulator> _ = database(statement)) {
            assertFalse(ConfirmChangeNameEvent.claimUsername(7, "bob"));
        }
    }

    @Test
    void nothingChangesBeforeTheClaimAndTheSetIsLowercase() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/users/ConfirmChangeNameEvent.java"));

        int claim = source.indexOf("claimUsername(this.client");
        assertTrue(claim > 0);
        assertTrue(claim < source.indexOf("getUserInfo().setUsername(name)"));
        assertTrue(claim < source.indexOf("room.setOwnerName(name)"));
        assertTrue(claim < source.indexOf("INSERT INTO namechange_log"));
        assertTrue(source.contains("String key = name.toLowerCase(Locale.ROOT);"));
        assertTrue(source.contains("changingUsernames.add(key);"));
    }
}
