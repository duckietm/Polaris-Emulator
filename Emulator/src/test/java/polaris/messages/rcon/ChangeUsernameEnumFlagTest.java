package polaris.messages.rcon;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.sql.PreparedStatement;
import org.junit.jupiter.api.Test;

/**
 * allow_name_change is ENUM('0','1'). Written as a boolean, true is enum index 1, which is '0': granting a name change
 * to an offline user took it away instead.
 */
class ChangeUsernameEnumFlagTest {

    @Test
    void grantingWritesTheEnumValueOne() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        ChangeUsername.bindAllowNameChange(statement, true);

        verify(statement).setString(1, "1");
        verify(statement, never()).setBoolean(anyInt(), anyBoolean());
    }

    @Test
    void takingAwayWritesTheEnumValueZero() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        ChangeUsername.bindAllowNameChange(statement, false);

        verify(statement).setString(1, "0");
    }
}
