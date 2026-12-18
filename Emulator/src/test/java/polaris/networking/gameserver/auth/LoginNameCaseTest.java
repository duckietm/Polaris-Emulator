package polaris.networking.gameserver.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import org.junit.jupiter.api.Test;

/**
 * A hotel whose users.username has a binary collation matched a login only in the exact case it was stored in, so
 * DuckieTM could not log in as "duckietm".
 */
class LoginNameCaseTest {

    @Test
    void aNameTypedInAnotherCaseLogsInAsTheStoredName() throws Exception {
        Connection conn = this.users(false, "DuckieTM");

        assertEquals("DuckieTM", SessionEndpoints.loginName(conn, "duckietm"));
    }

    @Test
    void anExactMatchIsUsedAsItIs() throws Exception {
        Connection conn = this.users(true, "Other");

        assertEquals("DuckieTM", SessionEndpoints.loginName(conn, "DuckieTM"));
    }

    @Test
    void twoNamesThatDifferOnlyInCaseAreNotGuessedBetween() throws Exception {
        Connection conn = this.users(false, "DuckieTM", "DUCKIETM");

        assertEquals("duckietm", SessionEndpoints.loginName(conn, "duckietm"));
    }

    @Test
    void anUnknownNameStaysAsTyped() throws Exception {
        Connection conn = this.users(false);

        assertEquals("nobody", SessionEndpoints.loginName(conn, "nobody"));
    }

    private Connection users(boolean exactMatch, String... anyCaseMatches) throws Exception {
        ResultSet exact = mock(ResultSet.class);
        when(exact.next()).thenReturn(exactMatch);
        PreparedStatement exactStatement = mock(PreparedStatement.class);
        when(exactStatement.executeQuery()).thenReturn(exact);

        ResultSet anyCase = mock(ResultSet.class);
        Boolean[] more = new Boolean[anyCaseMatches.length];
        for (int i = 0; i < more.length; i++) {
            more[i] = i + 1 < anyCaseMatches.length;
        }
        if (anyCaseMatches.length == 0) {
            when(anyCase.next()).thenReturn(false);
        } else {
            when(anyCase.next()).thenReturn(true, more);
            when(anyCase.getString("username")).thenReturn(anyCaseMatches[0]);
        }
        PreparedStatement anyCaseStatement = mock(PreparedStatement.class);
        when(anyCaseStatement.executeQuery()).thenReturn(anyCase);

        Connection conn = mock(Connection.class);
        when(conn.prepareStatement(contains("WHERE username = ?"))).thenReturn(exactStatement);
        when(conn.prepareStatement(contains("LOWER(username)"))).thenReturn(anyCaseStatement);
        return conn;
    }
}
