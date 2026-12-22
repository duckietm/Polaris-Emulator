package polaris.hotel.livecam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LivecamTicketsTest {

    @Test
    void aTicketWorksOnceForItsUser() {
        LivecamTickets tickets = new LivecamTickets();
        String ticket = tickets.issue(42, 1_000, 60);

        assertNotNull(ticket);
        assertTrue(ticket.startsWith(LivecamTickets.PREFIX));
        assertTrue(LivecamTickets.isLivecamTicket(ticket));
        assertEquals(42, tickets.consume(ticket, 2_000));
        assertEquals(0, tickets.consume(ticket, 2_000), "used up");
    }

    @Test
    void anExpiredOrUnknownTicketIsRefused() {
        LivecamTickets tickets = new LivecamTickets();
        String ticket = tickets.issue(42, 1_000, 60);

        assertEquals(0, tickets.consume(ticket, 61_000));
        assertEquals(0, tickets.consume(LivecamTickets.PREFIX + "made-up", 1_000));
        assertEquals(0, tickets.consume("nitro-normal-sso", 1_000), "a user ticket is never a livecam ticket");
        assertEquals(0, tickets.consume(null, 1_000));
        assertEquals(0, tickets.consume(LivecamTickets.PREFIX + "x".repeat(200), 1_000));
    }

    @Test
    void ticketsAreRandomAndCappedPerUser() {
        LivecamTickets tickets = new LivecamTickets();
        String first = tickets.issue(7, 0, 60);
        for (int i = 1; i < LivecamTickets.MAX_PENDING_PER_USER; i++) {
            assertNotEquals(first, tickets.issue(7, 0, 60));
        }
        assertNull(tickets.issue(7, 0, 60), "a user cannot pile up tickets");
        assertNotNull(tickets.issue(8, 0, 60), "another user still can");
        assertNotNull(tickets.issue(7, 60_000, 60), "expired ones no longer count");
        assertNull(tickets.issue(0, 0, 60), "only for a signed-in user");
    }

    @Test
    void theHotelWideCapHolds() {
        LivecamTickets tickets = new LivecamTickets();
        for (int user = 1; user <= LivecamTickets.MAX_PENDING; user++) {
            assertNotNull(tickets.issue(user, 0, 60));
        }
        assertNull(tickets.issue(LivecamTickets.MAX_PENDING + 1, 0, 60));
        assertEquals(LivecamTickets.MAX_PENDING, tickets.pendingCount());
    }
}
