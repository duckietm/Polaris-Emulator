package polaris.hotel.users.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import com.zaxxer.hikari.HikariDataSource;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.database.Database;
import polaris.hotel.users.User;

class EffectsComponentPublishPersistedTest {
    private static EffectsComponent component(User user) throws Exception {
        Database database = mock(Database.class);
        HikariDataSource dataSource = mock(HikariDataSource.class);
        when(database.getDataSource()).thenReturn(dataSource);
        when(dataSource.getConnection()).thenThrow(new SQLException("no database in this test"));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getDatabase).thenReturn(database);
            return new EffectsComponent(user);
        }
    }

    private static EffectsComponent.UserEffect row(int effect, int total, int duration) {
        EffectsComponent.UserEffect row = new EffectsComponent.UserEffect(effect, 1);
        row.total = total;
        row.duration = duration;
        return row;
    }

    @Test
    void aNewEffectIsAdded() throws Exception {
        EffectsComponent effects = component(mock(User.class, RETURNS_DEEP_STUBS));
        EffectsComponent.UserEffect persisted = row(4, 3, 86400);

        effects.publishPersistedEffect(persisted);

        assertSame(persisted, effects.effects.get(4));
    }

    @Test
    void aLoadedEffectTakesTheNewStackAndKeepsItsActivation() throws Exception {
        EffectsComponent effects = component(mock(User.class, RETURNS_DEEP_STUBS));
        EffectsComponent.UserEffect loaded = row(4, 1, 86400);
        loaded.activationTimestamp = 1234;
        effects.effects.put(4, loaded);

        effects.publishPersistedEffect(row(4, 6, 0));

        assertSame(loaded, effects.effects.get(4), "the loaded effect stays, so its activation is kept");
        assertEquals(6, loaded.total, "logging out must not write the old stack back");
        assertEquals(0, loaded.duration);
        assertEquals(1234, loaded.activationTimestamp);
    }

    @Test
    void aRankEffectIsLeftAlone() throws Exception {
        EffectsComponent effects = component(mock(User.class, RETURNS_DEEP_STUBS));
        EffectsComponent.UserEffect rank = row(4, 1, 0);
        rank.isRankEnable = true;
        effects.effects.put(4, rank);

        effects.publishPersistedEffect(row(4, 5, 86400));

        assertSame(rank, effects.effects.get(4));
        assertEquals(1, rank.total);
    }

    @Test
    void aUserWithoutAClientStillGetsTheEffect() throws Exception {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        EffectsComponent effects = component(user);
        when(user.getClient()).thenReturn(null);

        effects.addEffect(row(9, 1, 86400));

        assertTrue(effects.ownsEffect(9));
    }
}
