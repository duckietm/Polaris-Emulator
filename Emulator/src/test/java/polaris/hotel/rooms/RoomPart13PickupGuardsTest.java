package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Furni taken out of the room for a user, and a rented space picked up. */
class RoomPart13PickupGuardsTest {

    private static String flat(String path) throws Exception {
        return Files.readString(Path.of(path)).replaceAll("\\s+", " ");
    }

    @Test
    void ejectingAUsersFurniLeavesTheRoomIdToThePickUp() throws Exception {
        String source = flat("src/main/java/polaris/hotel/rooms/RoomItemOwnershipService.java");
        int start = source.indexOf("void ejectUserFurniture(int userId)");
        int end = source.indexOf("void ejectAll(User exemptOwner)", start);
        String eject = source.substring(start, end);

        assertFalse(eject.contains("setRoomId(0)"), "a furni pickUp refuses must keep its room");
        assertTrue(eject.contains("!(item instanceof InteractionPostIt)"));
    }

    @Test
    void aRentedSpacePickedUpEndsTheRent() throws Exception {
        String source = flat("src/main/java/polaris/hotel/items/interactions/InteractionRentableSpace.java");

        assertTrue(source.contains(
                "public void onPickUp(Room room) { super.onPickUp(room); if (this.renterId > 0) this.endRent(); }"));
    }
}
