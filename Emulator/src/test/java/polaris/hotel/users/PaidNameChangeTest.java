package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import polaris.core.ConfigurationManager;

class PaidNameChangeTest {
    private static final int DAY = 86_400;

    private int balance = 10;
    private final List<Integer> refunds = new ArrayList<>();

    private int buy(int price, int daysLeft, boolean allowed, boolean grantWorks) {
        return PaidNameChange.buy(
                price,
                daysLeft,
                allowed,
                credits -> {
                    if (this.balance < credits) return false;
                    this.balance -= credits;
                    return true;
                },
                credits -> {
                    this.refunds.add(credits);
                    this.balance += credits;
                },
                () -> grantWorks);
    }

    @Test
    void buysAChangeForItsPrice() {
        assertEquals(PaidNameChange.OK, buy(4, 0, false, true));
        assertEquals(6, this.balance);
        assertEquals(PaidNameChange.OK, buy(0, 0, false, true));
        assertEquals(6, this.balance);
    }

    @Test
    void refusesWhileOffAllowedCoolingDownOrPoor() {
        assertEquals(PaidNameChange.DISABLED, buy(PaidNameChange.NOT_OFFERED, 0, false, true));
        assertEquals(PaidNameChange.ALREADY_ALLOWED, buy(4, 0, true, true));
        assertEquals(PaidNameChange.COOLDOWN, buy(4, 3, false, true));
        assertEquals(PaidNameChange.NOT_ENOUGH_CREDITS, buy(11, 0, false, true));
        assertEquals(10, this.balance);
    }

    @Test
    void refundsWhenThePermissionCannotBeStored() {
        assertEquals(PaidNameChange.FAILED, buy(4, 0, false, false));
        assertEquals(10, this.balance);
        assertEquals(List.of(4), this.refunds);
    }

    @Test
    void countsTheCooldownInWholeDaysRoundedUp() {
        int now = 100_000_000;
        assertEquals(0, PaidNameChange.daysLeft(0, now, 30));
        assertEquals(0, PaidNameChange.daysLeft(now - 30 * DAY, now, 30));
        assertEquals(1, PaidNameChange.daysLeft(now - 30 * DAY + 1, now, 30));
        assertEquals(30, PaidNameChange.daysLeft(now, now, 30));
        assertEquals(0, PaidNameChange.daysLeft(now, now, 0));
    }

    @Test
    void isOffUntilEnabledAndNeverNegative() {
        ConfigurationManager config = mock(ConfigurationManager.class);
        assertEquals(PaidNameChange.NOT_OFFERED, PaidNameChange.price(config));
        assertEquals(PaidNameChange.NOT_OFFERED, PaidNameChange.price(null));
        when(config.getBoolean(PaidNameChange.ENABLED_KEY, false)).thenReturn(true);
        when(config.getInt(PaidNameChange.PRICE_KEY, 0)).thenReturn(-3);
        assertEquals(0, PaidNameChange.price(config));
        when(config.getInt(PaidNameChange.COOLDOWN_KEY, 30)).thenReturn(-1);
        assertEquals(0, PaidNameChange.cooldownDays(config));
    }

    @Test
    void readsTheLastChangeAndStoresThePermission() throws Exception {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        ResultSet set = mock(ResultSet.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);
        when(statement.executeQuery()).thenReturn(set);
        when(set.next()).thenReturn(true);
        when(set.getInt(1)).thenReturn(1234);
        when(statement.executeUpdate()).thenReturn(1, 0);

        assertEquals(1234, PaidNameChange.lastChange(dataSource, 7));
        assertTrue(PaidNameChange.storeAllowed(dataSource, 7));
        assertFalse(PaidNameChange.storeAllowed(dataSource, 7));
        assertFalse(PaidNameChange.storeAllowed(null, 7));
    }
}
