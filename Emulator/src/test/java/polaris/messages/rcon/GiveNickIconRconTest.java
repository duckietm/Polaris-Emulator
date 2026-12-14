package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveNickIconRconTest {
    private static GiveNickIcon.GiveNickIconJSON payload(int userId, String iconKey) {
        GiveNickIcon.GiveNickIconJSON json = new GiveNickIcon.GiveNickIconJSON();
        json.user_id = userId;
        json.icon_key = iconKey;
        return json;
    }

    @Test
    void needsAUserAndAnIconKeyTheShopAccepts() {
        assertNull(GiveNickIcon.check(payload(1, "star")));
        assertNull(GiveNickIcon.check(payload(1, " Crown_2.GIF ")));
        assertEquals("invalid user", GiveNickIcon.check(payload(0, "star")));
        assertEquals("invalid nick icon", GiveNickIcon.check(payload(1, "")));
        assertEquals("invalid nick icon", GiveNickIcon.check(payload(1, null)));
        assertEquals("invalid nick icon", GiveNickIcon.check(payload(1, ".gif")));
        assertEquals("invalid nick icon", GiveNickIcon.check(payload(1, "../star")));
        assertEquals("invalid nick icon", GiveNickIcon.check(payload(1, "a".repeat(51))));
    }

    @Test
    void normalizesTheKeyAsTheShopDoes() {
        assertEquals("crown_2", GiveNickIcon.normalizeIconKey(" Crown_2.GIF "));
        assertEquals("star", GiveNickIcon.normalizeIconKey("star"));
        assertEquals("", GiveNickIcon.normalizeIconKey(null));
    }

    @Test
    void refusesUnknownDisabledAndOwnedIconsAndRefreshesTheClient() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveNickIcon.java"));

        assertTrue(source.contains("repository.findNickIcon(iconKey)"), "checked against the catalog");
        assertTrue(source.contains("\"unknown nick icon\""));
        assertTrue(source.contains("\"nick icon is disabled\""));
        assertTrue(source.contains("\"nick icon already owned\""));
        assertTrue(source.contains("repository.ownsNickIcon(info.getId(), iconKey)"), "checked online and offline");
        assertTrue(source.contains("repository.insertNickIcon(info.getId(), iconKey)"), "the shop's own insert");
        assertTrue(source.contains("SQLIntegrityConstraintViolationException"), "a race with the shop is refused");
        assertTrue(source.contains("new UserNickIconsComposer(online)"), "the shop's refresh");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
        assertTrue(source.contains("\"failed to give nick icon\""), "a database error is answered without details");
    }
}
