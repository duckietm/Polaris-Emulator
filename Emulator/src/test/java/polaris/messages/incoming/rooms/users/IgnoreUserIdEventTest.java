package polaris.messages.incoming.rooms.users;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class IgnoreUserIdEventTest {
    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/" + path));
    }

    @Test
    void theHeaderMatchesTheRendererAndIsRegistered() throws Exception {
        assertTrue(source("polaris/messages/incoming/Incoming.java").contains("IgnoreUserIdEvent = 3314"));
        assertTrue(source("polaris/messages/PacketManager.java")
                .contains("Incoming.IgnoreUserIdEvent, IgnoreUserIdEvent.class"));
    }

    @Test
    void itRefusesTheSenderAndAnswersEveryStoredIgnore() throws Exception {
        String handler = source("polaris/messages/incoming/rooms/users/IgnoreUserIdEvent.java");

        assertTrue(handler.contains("userId <= 0 || self == null || userId == self.getUserInfo().getId()"));
        assertTrue(handler.contains("self.getUserStats().ignoreUser(this.client, userId)"));
        assertTrue(handler.contains("new RoomUserIgnoredComposer(userId, RoomUserIgnoredComposer.IGNORED)"));
        assertTrue(!handler.contains("room.getUser(userId)"), "the answer does not depend on who is in the room");
    }

    @Test
    void ignoringSomebodyWhoIsOfflineNoLongerThrows() throws Exception {
        String stats = source("polaris/hotel/users/UserStats.java");

        assertTrue(stats.contains("if (target != null"));
        assertTrue(stats.contains("&& target.hasPermission(Permission.ACC_UNIGNORABLE)) {"));
    }
}
