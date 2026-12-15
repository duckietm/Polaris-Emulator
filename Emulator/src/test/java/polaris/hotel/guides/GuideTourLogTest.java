package polaris.hotel.guides;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.database.SqlQueries;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;

/** A finished guide tour is written once to guide_tours, with the newcomer's recommendation. */
class GuideTourLogTest {

    private static User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        return user;
    }

    @SuppressWarnings("unchecked")
    private static Set<GuideTour> tours(GuideManager manager) throws Exception {
        Field field = GuideManager.class.getDeclaredField("activeTours");
        field.setAccessible(true);
        return (Set<GuideTour>) field.get(manager);
    }

    @Test
    void theEntryCarriesTheTour() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_500);
            GuideTour tour = new GuideTour(user(7), "x".repeat(300));
            tour.setHelper(user(9));
            tour.setStartTime(1_000);
            tour.addMessage(new GuideChatMessage(7, "hi", 1));
            tour.end();
            tour.setWouldRecommend(GuideRecommendStatus.YES);

            GuideTourLog.Entry entry = GuideTourLog.entryOf(tour);

            assertEquals(9, entry.helperId());
            assertEquals(7, entry.noobId());
            assertEquals(GuideTourLog.MAX_REQUEST, entry.helpRequest().length());
            assertEquals("yes", entry.recommended());
            assertEquals(1_000, entry.startedAt());
            assertEquals(1_500, entry.endedAt());
            assertEquals(1, entry.messages());
        }
    }

    @Test
    void aTourWithoutHelperOrAnswerIsWrittenAsUnknown() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));
            GuideTourLog.Entry entry = GuideTourLog.entryOf(new GuideTour(user(7), null));

            assertEquals(0, entry.helperId());
            assertEquals("", entry.helpRequest());
            assertEquals("unknown", entry.recommended());
        }
    }

    @Test
    void theRecommendationOfAnEndedTourIsWrittenOnce() throws Exception {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class);
                MockedStatic<SqlQueries> sql = mockStatic(SqlQueries.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));
            platform.when(WiredPlatform::database).thenReturn(mock(Database.class));
            GuideManager manager = new GuideManager();
            GuideTour tour = new GuideTour(user(7), "help");
            tour.setHelper(user(9));
            tours(manager).add(tour);

            manager.recommend(tour, true);
            sql.verify(() -> SqlQueries.update(anyString(), any(Object[].class)), never());
            assertSame(tour, manager.getGuideTourByNoob(tour.getNoob()), "a tour still going on is kept");

            tour.end();
            manager.recommend(tour, true);
            manager.recommend(tour, false);
            tour.finish();

            sql.verify(
                    () -> SqlQueries.update(
                            eq(GuideTourLog.INSERT), eq(9), eq(7), eq("help"), eq("yes"), any(), any(), eq(0)),
                    times(1));
        }
    }
}
