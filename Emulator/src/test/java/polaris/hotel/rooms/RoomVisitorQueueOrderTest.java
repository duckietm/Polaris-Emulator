package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;
import polaris.messages.outgoing.rooms.RoomQueueStatusMessage;

/** Club members go first in the visitor queue, and each waiter is told the number of people really ahead of them. */
class RoomVisitorQueueOrderTest {
    private static final int VISITOR = RoomQueueStatusMessage.TARGET_VISITOR;
    private static final int SPECTATOR = RoomQueueStatusMessage.TARGET_SPECTATOR;

    /** Users 10 and 11 have HC. */
    private static final IntPredicate CLUB = userId -> userId == 10 || userId == 11;

    @Test
    void aClubMemberPassesTheVisitorsWithoutHc() {
        assertEquals(10, RoomVisitorQueueSupport.nextInLine(line(1, 2, 10, 3, 11), CLUB));
        assertEquals(1, RoomVisitorQueueSupport.nextInLine(line(1, 2, 3), CLUB));
        assertNull(RoomVisitorQueueSupport.nextInLine(line(), CLUB));
    }

    @Test
    void theSpectatorQueueKeepsItsOrder() {
        Map<Integer, Integer> line = line(1, 10);
        line.put(1, SPECTATOR);
        assertEquals(1, RoomVisitorQueueSupport.nextInLine(line, CLUB), "a spectator at the front keeps their turn");

        line = line(1, 10);
        line.put(10, SPECTATOR);
        assertEquals(1, RoomVisitorQueueSupport.nextInLine(line, CLUB), "HC counts in the visitor queue only");
    }

    @Test
    void everyPositionMatchesTheOrderTheyAreLetInIn() {
        Map<Integer, Integer> line = line(1, 10, 2, 11);
        line.put(4, SPECTATOR);

        for (int position : List.of(1, 2, 3, 4)) {
            int userId = List.of(10, 11, 1, 2).get(position - 1);
            Map<String, Integer> sizes = RoomVisitorQueueSupport.visitorQueueSizes(line, userId, CLUB);

            assertEquals(List.of("c", "d"), List.copyOf(sizes.keySet()), "both types, so HC reads its own text");
            assertEquals(position - 1, sizes.get(CLUB.test(userId) ? "c" : "d"));
        }

        line.remove(4);
        for (int userId : List.of(10, 11, 1, 2)) {
            assertEquals(userId, RoomVisitorQueueSupport.nextInLine(line, CLUB));
            line.remove(userId);
        }
    }

    private static Map<Integer, Integer> line(int... userIds) {
        Map<Integer, Integer> line = new LinkedHashMap<>();
        for (int userId : userIds) {
            line.put(userId, VISITOR);
        }
        return line;
    }
}
