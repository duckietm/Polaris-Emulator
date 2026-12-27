package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.messages.incoming.Incoming;

/** Reading the guide advertisement counts once, whichever button was pressed and however often it is sent. */
class GuideAdvertisementReadEventTest {
    @Test
    void theAdvertisementCountsOnce() throws Exception {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<AchievementManager> achievements = mockStatic(AchievementManager.class)) {
            GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
            Achievement achievement = mock(Achievement.class);
            when(environment.getAchievementManager().getAchievement("GuideAdvertisementReader"))
                    .thenReturn(achievement);
            User user = mock(User.class, RETURNS_DEEP_STUBS);
            GameClient client = mock(GameClient.class);
            when(client.getUser()).thenReturn(user);
            when(user.getUserStats().getAchievementProgress(achievement)).thenReturn(0, 1);

            GuideAdvertisementReadEvent event = new GuideAdvertisementReadEvent();
            event.client = client;
            event.handle();
            event.handle();

            achievements.verify(() -> AchievementManager.progressAchievement(user, achievement), times(1));
            assertEquals(2084, Incoming.GuideAdvertisementReadEvent);
        }
    }
}
