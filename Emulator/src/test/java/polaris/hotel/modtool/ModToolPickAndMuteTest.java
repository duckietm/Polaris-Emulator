package polaris.hotel.modtool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.users.User;

/** A ticket is picked by one moderator only, and a mute lasts as long as the level that is applied. */
class ModToolPickAndMuteTest {

    private static User moderator(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        when(user.getUserInfo().getUsername()).thenReturn("mod" + id);
        return user;
    }

    @Test
    void theSecondModeratorCannotPickATicketAlreadyPicked() {
        ModToolManager manager = mock(ModToolManager.class, org.mockito.Answers.CALLS_REAL_METHODS);
        org.mockito.Mockito.doNothing().when(manager).updateTicketToMods(org.mockito.ArgumentMatchers.any());
        ModToolIssue issue = mock(ModToolIssue.class);
        issue.state = ModToolTicketState.OPEN;

        try (MockedStatic<Emulator> _ = mockStatic(Emulator.class, RETURNS_DEEP_STUBS)) {
            assertTrue(manager.tryPickTicket(issue, moderator(1), i -> i.state != ModToolTicketState.PICKED));
            assertFalse(manager.tryPickTicket(issue, moderator(2), i -> i.state != ModToolTicketState.PICKED));
        }

        assertEquals(1, issue.modId);
        assertEquals("mod1", issue.modName);
    }

    @Test
    void aMuteLastsTheHoursOfItsOwnLevel() {
        assertEquals(6, ModToolSanctions.muteHours(new ModToolSanctionLevelItem(2, "MUTE", 6, 0)));
        assertEquals(0, ModToolSanctions.muteHours(new ModToolSanctionLevelItem(3, "BAN", 720, 0)));
        assertEquals(0, ModToolSanctions.muteHours(null));
        assertEquals(6, ModToolSanctions.appliedHours(new ModToolSanctionLevelItem(2, "MUTE", 6, 0), 6));
    }
}
