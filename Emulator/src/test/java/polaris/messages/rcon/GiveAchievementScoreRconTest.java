package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveAchievementScoreRconTest {
    private static GiveAchievementScore.GiveAchievementScoreJSON payload(int userId, int amount) {
        GiveAchievementScore.GiveAchievementScoreJSON json = new GiveAchievementScore.GiveAchievementScoreJSON();
        json.user_id = userId;
        json.amount = amount;
        return json;
    }

    @Test
    void needsAUserAndAPositiveAmountUnderTheCeiling() {
        assertNull(GiveAchievementScore.check(payload(1, 250), 10_000));
        assertEquals("invalid user", GiveAchievementScore.check(payload(0, 250), 10_000));
        assertEquals("invalid amount", GiveAchievementScore.check(payload(1, 0), 10_000));
        assertEquals("invalid amount", GiveAchievementScore.check(payload(1, -5), 10_000), "use updateuser to lower");
        assertEquals("amount exceeds rcon grant ceiling", GiveAchievementScore.check(payload(1, 10_001), 10_000));
    }

    @Test
    void theScoreStopsAtTheLargestInt() {
        assertEquals(250, GiveAchievementScore.room(1000, 250));
        assertEquals(1, GiveAchievementScore.room(Integer.MAX_VALUE - 1, 250));
        assertEquals(0, GiveAchievementScore.room(Integer.MAX_VALUE, 250));
    }

    @Test
    void savesOnlineAtOnceAndShowsTheScore() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveAchievementScore.java"));

        assertTrue(source.contains("stats.run();"), "an online grant must not live only in memory");
        assertTrue(source.contains("new UserAchievementScoreComposer(user)"), "the user sees the new score");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
        assertTrue(source.contains("LEAST(achievement_score + ?, 2147483647)"), "offline scores must not overflow");
    }
}
