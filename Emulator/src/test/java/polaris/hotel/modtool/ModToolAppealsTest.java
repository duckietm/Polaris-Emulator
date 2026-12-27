package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import polaris.Emulator;

/** An appealed report comes back to the moderators, and the way they close it is the answer to the appeal. */
class ModToolAppealsTest {
    private ModToolIssue issue;

    @BeforeEach
    void setUp() {
        try (MockedStatic<Emulator> emulator = Mockito.mockStatic(Emulator.class)) {
            this.issue = new ModToolIssue(1, "ann", 2, "bob", 0, "Test 1", ModToolTicketType.NORMAL);
        }
        this.issue.state = ModToolTicketState.CLOSED;
        this.issue.modId = 9;
        this.issue.modName = "mod";
        this.issue.closedTimestamp = 500;
    }

    @Test
    void anAppealedReportIsOpenAndNobodys() {
        this.issue.appealState = MyReportStatus.APPEAL_PENDING;

        assertSame(this.issue, ModToolAppeals.restore(this.issue));
        assertEquals(ModToolTicketState.OPEN, this.issue.state);
        assertEquals(-1, this.issue.modId);
        assertEquals("", this.issue.modName);
        assertEquals("[Appeal] Test 1", ModToolAppeals.messageOf(this.issue));
    }

    @Test
    void aModeratorWhoPickedItKeepsItOverARestart() {
        this.issue.appealState = MyReportStatus.APPEAL_PENDING;
        this.issue.state = ModToolTicketState.PICKED;

        ModToolAppeals.restore(this.issue);

        assertEquals(ModToolTicketState.PICKED, this.issue.state);
        assertEquals(9, this.issue.modId);
    }

    @Test
    void closingItAsHandledGrantsTheAppeal() {
        this.issue.appealState = MyReportStatus.APPEAL_PENDING;
        this.issue.sanctioned = true;

        ModToolAppeals.settle(this.issue);

        assertEquals(MyReportStatus.APPEAL_ACTION, this.issue.appealState);
        assertEquals(500, this.issue.appealResolvedTimestamp);
        assertEquals("Test 1", ModToolAppeals.messageOf(this.issue));
    }

    @Test
    void closingItWithoutASanctionUpholdsTheFirstDecision() {
        this.issue.appealState = MyReportStatus.APPEAL_PENDING;

        ModToolAppeals.settle(this.issue);

        assertEquals(MyReportStatus.APPEAL_NO_ACTION, this.issue.appealState);
    }

    @Test
    void aReportWithoutAnAppealIsLeftAlone() {
        ModToolAppeals.restore(this.issue);
        ModToolAppeals.settle(this.issue);

        assertEquals(ModToolTicketState.CLOSED, this.issue.state);
        assertEquals(MyReportStatus.APPEAL_NONE, this.issue.appealState);
        assertEquals(0, this.issue.appealResolvedTimestamp);
    }

    @Test
    void theTicketComesBackWhenTheAppealIsFiledAndAfterARestart() throws Exception {
        Path main = Path.of("src/main/java/polaris");
        String manager = Files.readString(main.resolve("hotel/modtool/ModToolManager.java"));
        String repository = Files.readString(main.resolve("hotel/modtool/MyReportStatusRepository.java"));
        String handler = Files.readString(main.resolve("messages/incoming/helper/AppealReportEvent.java"));

        assertTrue(manager.contains("WHERE state != 0 OR appeal_state = 1"));
        assertTrue(manager.contains("&& !ModToolAppeals.isPending(object)"));
        assertTrue(repository.contains("state = 1, mod_id = -1"));
        assertTrue(handler.contains("ModToolAppeals.reopen(reportId);"));
    }
}
