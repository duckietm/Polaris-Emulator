package polaris.messages.incoming.users;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.messages.incoming.Incoming;

/** Two links the client sends had no handler: a profile by name and a forum thread. */
class LinkRequestHandlersTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    @Test
    void theHeadersAreTheClientsOnes() {
        assertEquals(2249, Incoming.RequestUserProfileByNameEvent);
        assertEquals(3900, Incoming.GuildForumGetThreadEvent);
    }

    @Test
    void bothHandlersAreRegistered() throws Exception {
        String packets = Files.readString(MAIN.resolve("messages/PacketManager.java"));

        assertTrue(packets.contains(
                "this.registerHandler(Incoming.RequestUserProfileByNameEvent, RequestUserProfileByNameEvent.class);"));
        assertTrue(packets.contains(
                "this.registerHandler(Incoming.GuildForumGetThreadEvent, GuildForumGetThreadEvent.class);"));
    }

    @Test
    void onlyAPlausibleNameIsLookedUp() {
        assertTrue(RequestUserProfileByNameEvent.isLookupName("anna"));
        assertFalse(RequestUserProfileByNameEvent.isLookupName(""));
        assertFalse(RequestUserProfileByNameEvent.isLookupName("   "));
        assertFalse(RequestUserProfileByNameEvent.isLookupName(null));
        assertFalse(RequestUserProfileByNameEvent.isLookupName("x".repeat(65)));
    }

    @Test
    void theThreadIsOnlySentToReadersWhoMaySeeIt() throws Exception {
        String thread = Files.readString(MAIN.resolve("messages/incoming/guilds/forums/GuildForumGetThreadEvent.java"))
                .replaceAll("\\s+", " ");

        int readCheck = thread.indexOf("if (!guild.canUserReadForum(userId, member, hasStaffPermissions)) return;");
        int hiddenCheck = thread.indexOf(
                "if (!ForumThreadState.visibleTo(thread.getState(), hasStaffPermissions, isGuildAdministrator)) return;");
        int answer = thread.indexOf("new ThreadUpdatedMessageComposer(");

        assertTrue(readCheck > 0 && hiddenCheck > readCheck && answer > hiddenCheck);
    }
}
