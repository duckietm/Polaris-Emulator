package polaris.hotel.users;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.database.Database;

/** Trades, gifts and mentions of a blocked player: refused only with the setting on. */
class UserBlockRulesTest {
    private static final int SENDER = 5;

    @Test
    void aBlockRefusesContactOnlyWithTheSettingOn() {
        User receiver = mock(User.class, RETURNS_DEEP_STUBS);
        when(receiver.getUserStats().userBlocked(SENDER)).thenReturn(true);
        ConfigurationManager configuration = mock(ConfigurationManager.class);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            assertFalse(UserBlockRules.refusesContact(receiver, SENDER));

            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            assertFalse(UserBlockRules.refusesContact(receiver, SENDER));

            when(configuration.getBoolean(UserBlockRules.SETTING, false)).thenReturn(true);
            assertTrue(UserBlockRules.refusesContact(receiver, SENDER));
            assertFalse(UserBlockRules.refusesContact(receiver, SENDER + 1));
        }
    }

    @Test
    void theStoredListIsReadForAnOfflineReceiver() throws Exception {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        Database database = mock(Database.class, RETURNS_DEEP_STUBS);
        when(database.getDataSource()
                        .getConnection()
                        .prepareStatement(anyString())
                        .executeQuery()
                        .next())
                .thenReturn(true);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            platform.when(WiredPlatform::database).thenReturn(database);
            assertFalse(UserBlockRules.refusesContact(null, 9, SENDER));

            when(configuration.getBoolean(UserBlockRules.SETTING, false)).thenReturn(true);
            assertTrue(UserBlockRules.refusesContact(null, 9, SENDER));
        }
    }
}
