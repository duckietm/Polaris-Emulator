package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Favourite rooms that are not held in memory, and a teleporter two users could enter at once. */
class RoomBugHunt20ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void favouritesWorkForRoomsThatAreNotLoaded() throws Exception {
        String favorite = source("messages/incoming/rooms/RoomFavoriteEvent.java");
        String unfavorite = source("messages/incoming/rooms/RoomUnFavoriteEvent.java");
        String manager = source("hotel/rooms/RoomManager.java");

        assertTrue(favorite.contains("getRoomManager().loadRoom(roomId)"));
        assertFalse(favorite.contains("getRoomManager().getRoom(roomId)"));
        assertFalse(unfavorite.contains("getRoom("));
        assertTrue(unfavorite.contains("removeFavoriteRoom(roomId)"));

        int favourites = manager.indexOf("public ArrayList<Room> getRoomsFavourite(User user)");
        int end = manager.indexOf("return rooms;", favourites);
        assertTrue(manager.substring(favourites, end).contains("RoomManager.this.loadRoom(value)"));
    }

    @Test
    void aTeleporterInUseRefusesASecondUser() throws Exception {
        String teleport = source("hotel/items/interactions/InteractionTeleport.java");

        int guard = teleport.indexOf("if (this.isBoothTakenByOther(room, unit, currentLocation)) return;");
        int takeBooth = teleport.indexOf("this.roomUnitID = unit.getId();");

        assertTrue(guard > 0 && guard < takeBooth);
    }
}
