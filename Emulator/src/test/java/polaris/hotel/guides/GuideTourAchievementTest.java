package polaris.hotel.guides;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/**
 * A help request no guide took counted the guide achievements (and a declined one counted them twice), so a player
 * could farm them by asking for help while nobody was on duty; a guide on duty could also take their own request.
 */
class GuideTourAchievementTest {

    private static User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        return user;
    }

    @Test
    void aTourNobodyTookCountsNothing() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<AchievementManager> achievements = mockStatic(AchievementManager.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));

            GuideTour tour = new GuideTour(user(1), "help");
            tour.end();

            achievements.verify(
                    () -> AchievementManager.progressAchievement(any(User.class), any(Achievement.class)), times(0));
        }
    }

    @Test
    void aStartedTourCountsOnceEvenWhenEndedTwice() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<AchievementManager> achievements = mockStatic(AchievementManager.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));

            GuideTour tour = new GuideTour(user(1), "help");
            tour.setHelper(user(2));
            tour.markStarted();
            tour.markStarted();
            tour.end();
            tour.end();

            // GuideAdvertisementReader once, then GuideEnrollmentLifetime, GuideRequestHandler and GuideRequester once.
            achievements.verify(
                    () -> AchievementManager.progressAchievement(any(User.class), any(Achievement.class)), times(4));
            assertTrue(tour.isStarted());
        }
    }

    @Test
    void aGuideIsNotMatchedToTheirOwnRequest() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(mock(GameEnvironment.class, RETURNS_DEEP_STUBS));
            User noob = user(1);
            GuideTour tour = new GuideTour(noob, "help");

            assertTrue(GuideManager.isOwnRequest(tour, noob));
            assertTrue(GuideManager.isOwnRequest(tour, user(1)), "another session of the same account");
            assertFalse(GuideManager.isOwnRequest(tour, user(2)));
        }
    }

    @Test
    void aDeclineEndsTheTourOnceAndOnlyAnAcceptedGuideSeesTheRoom() throws Exception {
        String manager = Files.readString(Path.of("src/main/java/polaris/hotel/guides/GuideManager.java"))
                .replaceAll("\\s+", " ");
        String decline = manager.substring(
                manager.indexOf("public void declineTour("), manager.indexOf("static boolean isOwnRequest("));
        assertFalse(decline.contains("endSession"), decline);
        assertTrue(manager.contains("if (isOwnRequest(tour, set.getKey())) continue;"));

        String visit =
                Files.readString(Path.of("src/main/java/polaris/messages/incoming/guides/GuideVisitUserEvent.java"));
        assertTrue(visit.contains("tour != null && tour.isStarted()"));
    }
}
