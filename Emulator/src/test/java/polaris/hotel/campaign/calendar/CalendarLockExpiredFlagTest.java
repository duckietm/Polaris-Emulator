package polaris.hotel.campaign.calendar;

import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.sql.PreparedStatement;
import org.junit.jupiter.api.Test;

/**
 * lock_expired is ENUM('1','0'). Written as a boolean, false is enum index 0, which is no value: the strict SQL mode
 * refused the insert and a campaign with expired days open could not be created.
 */
class CalendarLockExpiredFlagTest {

    @Test
    void openExpiredDaysWritesTheEnumValueZero() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CalendarManager.bindLockExpired(statement, false);

        verify(statement).setString(5, "0");
        verify(statement, never()).setBoolean(anyInt(), anyBoolean());
    }

    @Test
    void lockedExpiredDaysWritesTheEnumValueOne() throws Exception {
        PreparedStatement statement = mock(PreparedStatement.class);

        CalendarManager.bindLockExpired(statement, true);

        verify(statement).setString(5, "1");
    }
}
