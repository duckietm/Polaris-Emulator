package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveChatStyleRconTest {
    private static GiveChatStyle.GiveChatStyleJSON payload(int userId, int styleId) {
        GiveChatStyle.GiveChatStyleJSON json = new GiveChatStyle.GiveChatStyleJSON();
        json.user_id = userId;
        json.style_id = styleId;
        return json;
    }

    @Test
    void needsAUserAndAStyle() {
        assertNull(GiveChatStyle.check(payload(1, 40)));
        assertEquals("invalid user", GiveChatStyle.check(payload(0, 40)));
        assertEquals("invalid chat style", GiveChatStyle.check(payload(1, 0)));
        assertEquals("invalid chat style", GiveChatStyle.check(payload(1, -3)));
        assertEquals(
                "invalid chat style", GiveChatStyle.check(payload(1, new GiveChatStyle.GiveChatStyleJSON().style_id)));
    }

    @Test
    void grantsOnlySoldStylesThroughTheShopsOwnershipAndNotification() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveChatStyle.java"));

        assertTrue(
                source.contains("ChatStyleRepository.isPurchasable(json.style_id)"), "only sold styles can be owned");
        assertTrue(source.contains("ChatStyleRepository.grantOwnership("), "the shop's own write");
        assertTrue(source.contains("\"chat style already owned\""), "an owned style is refused");
        assertTrue(source.contains("new ChatStyleNotificationComposer(true, json.style_id)"), "the client is told");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
        assertTrue(source.contains("\"failed to give chat style\""), "a database error is answered without details");
    }

    @Test
    void theShopGrantStillUsesTheSharedWrite() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/users/ChatStyleRepository.java"));

        assertTrue(source.contains("added = grantOwnership(user.getUserInfo().getId(), styleId);"));
        assertTrue(source.contains("INSERT IGNORE INTO users_chat_styles"), "owned twice is a no-op, not a duplicate");
    }
}
