package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementLevel;

class GiveAchievementRconTest {
    /** Levels 1, 2 and 3 at progress 1, 5 and 20. */
    private static Map<Integer, AchievementLevel> levels() {
        Map<Integer, AchievementLevel> levels = new LinkedHashMap<>();
        levels.put(1, new AchievementLevel(1, 0, 0, 10, 1));
        levels.put(2, new AchievementLevel(2, 0, 0, 10, 5));
        levels.put(3, new AchievementLevel(3, 0, 0, 10, 20));
        return levels;
    }

    private static GiveAchievement.GiveAchievementJSON payload() {
        GiveAchievement.GiveAchievementJSON json = new GiveAchievement.GiveAchievementJSON();
        json.user_id = 1;
        json.achievement = "RoomEntry";
        return json;
    }

    @Test
    void givesTheNextLevelByDefault() {
        assertEquals(1, GiveAchievement.targetLevel(levels(), 0, 0).level);
        assertEquals(2, GiveAchievement.targetLevel(levels(), 1, 0).level);
        assertEquals(2, GiveAchievement.targetLevel(levels(), 4, 0).level);
        assertEquals(3, GiveAchievement.targetLevel(levels(), 5, 0).level);
        assertNull(GiveAchievement.targetLevel(levels(), 20, 0), "a completed achievement has no next level");
    }

    @Test
    void givesTheLevelAskedFor() {
        assertEquals(3, GiveAchievement.targetLevel(levels(), 0, 3).level);
        assertEquals(1, GiveAchievement.targetLevel(levels(), 20, 1).level);
        assertNull(GiveAchievement.targetLevel(levels(), 0, 4));
    }

    @Test
    void refusesAMissingUserAchievementOrLevel() {
        assertNull(GiveAchievement.check(payload()));

        GiveAchievement.GiveAchievementJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveAchievement.check(json));

        json = payload();
        json.achievement = " ";
        assertEquals("invalid achievement", GiveAchievement.check(json));
        json.achievement_id = 7;
        assertNull(GiveAchievement.check(json), "an id alone is enough");
        json.achievement_id = -1;
        assertEquals("invalid achievement", GiveAchievement.check(json));

        json = payload();
        json.level = -1;
        assertEquals("invalid level", GiveAchievement.check(json));
    }

    @Test
    void skipsAchievementsTheHotelNeverProgresses() {
        Achievement achievement = mock(Achievement.class);
        for (short state : new short[] {0, 2, 3}) {
            achievement.state = state;
            assertFalse(GiveAchievement.isEnabled(achievement), "state " + state);
        }
        achievement.state = 1;
        assertTrue(GiveAchievement.isEnabled(achievement));
    }

    @Test
    void goesThroughTheHotelsOwnProgressSoBadgesAndRewardsCome() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveAchievement.java"));

        assertTrue(source.contains("AchievementManager.progressAchievement(user, achievement, missing)"));
        assertTrue(source.contains("AchievementManager.queueProgressForNextLogin(json.user_id, achievement, missing)"));
        assertTrue(source.contains("FROM users_achievements_queue"), "progress already queued must count");
        assertTrue(source.contains("AchievementManager.processQueuedAchievements(online)"));
    }
}
