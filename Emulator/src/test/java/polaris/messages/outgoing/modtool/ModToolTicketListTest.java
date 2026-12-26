package polaris.messages.outgoing.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import polaris.Emulator;
import polaris.hotel.modtool.ModToolIssue;
import polaris.hotel.modtool.ModToolTicketState;
import polaris.hotel.modtool.ModToolTicketType;

class ModToolTicketListTest {
    @Test
    void theReportsWaitingLongestAreListedFirst() {
        Map<Integer, ModToolIssue> tickets = new HashMap<>();

        try (MockedStatic<Emulator> _ = Mockito.mockStatic(Emulator.class)) {
            for (int id = 1; id <= 300; id++) {
                ModToolIssue issue = new ModToolIssue(1, "a", 2, "b", 0, "", ModToolTicketType.NORMAL);
                issue.id = id;
                issue.timestamp = 1_000 - id;
                tickets.put(id, issue);
            }
        }

        tickets.get(300).state = ModToolTicketState.CLOSED;

        List<ModToolIssue> listed = ModToolComposer.oldestOpen(tickets);

        assertEquals(ModToolComposer.MAX_TICKETS, listed.size());
        assertEquals(299, listed.getFirst().id);
        assertEquals(100, listed.getLast().id);
    }

    @Test
    void theAgeOfTheLastSanctionIsInHours() {
        assertEquals(0, ModToolUserInfoComposer.sanctionAgeHours(0, 100_000));
        assertEquals(2, ModToolUserInfoComposer.sanctionAgeHours(100_000 - 7_300, 100_000));
    }
}
