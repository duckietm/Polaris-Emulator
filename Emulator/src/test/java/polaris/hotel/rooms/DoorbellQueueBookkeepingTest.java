package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A doorbell that was turned away left the visitor's queue id (or their place in the full room's line) behind. */
class DoorbellQueueBookkeepingTest {

    private static String source(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path));
    }

    @Test
    void visitorsTurnedAwayForWantOfARightsHolderLoseTheirQueueId() throws Exception {
        String cycle = source("hotel/rooms/RoomCycleManager.java");
        int denied = cycle.indexOf("new RoomAccessDeniedComposer(room.getId(), \"\")");
        int reset = cycle.indexOf("queuedUser.getUserInfo().setRoomQueueId(0);");

        assertTrue(denied > 0 && reset > denied, "the denied visitor's queue id is cleared");
    }

    @Test
    void aDeniedVisitorLeavesTheFullRoomLineToo() throws Exception {
        String handler = source("messages/incoming/rooms/HandleDoorbellEvent.java");
        int deny = handler.indexOf("new HotelViewComposer()");
        int leaveLine = handler.indexOf("RoomVisitorQueueSupport.remove(");

        assertTrue(deny > 0 && leaveLine > deny, "the deny branch takes them out of the visitor line");
    }
}
