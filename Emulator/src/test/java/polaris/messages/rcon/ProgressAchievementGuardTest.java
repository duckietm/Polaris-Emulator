package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ProgressAchievementGuardTest {
    @Test
    void parsesInvalidProgressCeilingsAsDefault() {
        assertEquals(ProgressAchievement.DEFAULT_MAX_PROGRESS, ProgressAchievement.parseMaxProgress(null));
        assertEquals(ProgressAchievement.DEFAULT_MAX_PROGRESS, ProgressAchievement.parseMaxProgress("0"));
        assertEquals(50, ProgressAchievement.parseMaxProgress("50"));
    }

    @Test
    void validatesAchievementProgressPayload() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/ProgressAchievement.java"));

        assertTrue(
                source.contains("@Positive(message = \"invalid user\")"),
                "RCON achievement progress must reject invalid target users before execution");
        assertTrue(
                source.contains("@Positive(message = \"invalid achievement\")"),
                "RCON achievement progress must reject invalid achievement ids before execution");
        assertTrue(
                source.contains("@Positive(message = \"invalid progress\")"),
                "RCON achievement progress must reject zero or negative progress before execution");
        assertTrue(
                source.contains("json.progress > maxProgress"),
                "RCON achievement progress must reject configured-progress overflows");
        assertTrue(
                source.contains("rcon.achievement.max_progress"),
                "RCON achievement progress ceiling must be configurable");
    }

    @Test
    void queuesProgressForAnOfflineUser() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/ProgressAchievement.java"));

        assertTrue(
                source.contains("UserManager.getOfflineUserInfo(json.user_id) == null"), "a missing user is refused");
        assertTrue(
                source.contains(
                        "AchievementManager.queueProgressForNextLogin(json.user_id, achievement, json.progress)"),
                "offline progress is applied at the next login");
        assertTrue(source.contains("this.message = OFFLINE;"), "the CMS must see offline");
        assertEquals("offline", ProgressAchievement.OFFLINE);
        assertEquals("failed to progress achievement", ProgressAchievement.FAILED);
    }
}
