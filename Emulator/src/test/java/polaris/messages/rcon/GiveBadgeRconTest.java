package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class GiveBadgeRconTest {
    @Test
    void splitsTheCodesAndGivesEachOnce() {
        assertEquals(List.of("ACH_Login1"), GiveBadge.codes("ACH_Login1"));
        assertEquals(List.of("ADM", "NL-01"), GiveBadge.codes("ADM;NL-01;adm"), "the column ignores case");
    }

    @Test
    void refusesTheWholeCallForOneBadCode() {
        assertNull(GiveBadge.codes(null));
        assertNull(GiveBadge.codes(" "));
        assertNull(GiveBadge.codes("A;;B"), "an empty code used to be written for offline users");
        assertNull(GiveBadge.codes("A;"));
        assertNull(GiveBadge.codes("A".repeat(33)), "users_badges.badge_code holds 32 characters");
        assertNull(GiveBadge.codes("A%"));
    }

    @Test
    void aSystemErrorOutranksARefusal() {
        assertEquals(RCONMessage.STATUS_ERROR, GiveBadge.worse(RCONMessage.STATUS_OK, RCONMessage.STATUS_ERROR));
        assertEquals(RCONMessage.SYSTEM_ERROR, GiveBadge.worse(RCONMessage.SYSTEM_ERROR, RCONMessage.STATUS_ERROR));
        assertEquals(RCONMessage.SYSTEM_ERROR, GiveBadge.worse(RCONMessage.STATUS_ERROR, RCONMessage.SYSTEM_ERROR));
    }

    @Test
    void keepsTheAnswersTheCmsReadsAndHidesDatabaseErrors() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveBadge.java"));

        assertTrue(source.contains("\"commands.succes.cmd_badge.given\""));
        assertTrue(
                source.contains("\"commands.error.cmd_badge.already_owns\""), "the CMS accepts an \"already\" answer");
        assertTrue(source.contains("connection.rollback()"), "an offline grant is all or none");
        assertFalse(source.contains("e.getMessage()"), "a database error must not be sent to the caller");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
    }
}
