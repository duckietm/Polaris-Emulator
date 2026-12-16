package polaris.messages.incoming.housekeeping;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Adding HC days to an offline user started from now and threw away what was left; the action log, with the
 * text of every internal note in it, was open to any operator.
 */
class HousekeepingOfflineHcAndLogTest {
    private static final Path BASE = Path.of("src/main/java/polaris/messages/incoming/housekeeping");

    private static String source(String name) throws Exception {
        return Files.readString(BASE.resolve(name)).replaceAll("\\s+", " ");
    }

    @Test
    void anOfflineSubscriptionIsChangedWhereClubStatusIsKept() throws Exception {
        String source = source("HousekeepingSetHcSubscriptionEvent.java");

        assertTrue(source.contains("UserManager.getOfflineUserInfo(userId)"));
        assertTrue(source.contains("stats.createSubscription(Subscription.CLUB, extension);"));
        assertTrue(source.contains("stats.removeSubscription(Subscription.CLUB, -1);"));
        assertFalse(source.contains("UPDATE users_settings SET club_expire_timestamp"));
    }

    @Test
    void theLogIsTheUsersAreasAndHoldsNoNoteText() throws Exception {
        assertTrue(source("HousekeepingListActionLogEvent.java").contains("return HousekeepingAreas.USERS;"));

        String note = source("HousekeepingUserNoteEvent.java");
        assertTrue(note.contains("\"note_length=\" + note.length()"));
        assertFalse(note.contains("\"note=\" +"));
    }
}
