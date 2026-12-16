package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RoomFacadeArchitectureTest {

    private static final Path ROOM_SOURCE = Path.of("src/main/java/polaris/hotel/rooms/Room.java");

    @Test
    void roomRemainsACompatibilityFacadeInsteadOfRegainingInfrastructureLogic() throws Exception {
        String source = Files.readString(ROOM_SOURCE);

        // 2170: the AIR 13 wired settings added three one-line delegations (roll back, timezone
        // read, three-argument save). 2171: the rights-only entry access load delegation.
        // 2177: rooms.date_created carried as a field with its getter for housekeeping.
        // 2186: the soundboard room mode getter and setter, delegating to the media session.
        // 2188: claimItem, the one-line delegation an item consumer claims through.
        // 2196: hasModerationRights, the one-line delegation to the rights manager.
        // 2209: the timed mute's end time (field, muteUntil, getter); RoomCycleManager lifts it.
        // Raise this only for delegations and plain data, never for logic.
        assertTrue(
                source.lines().count() <= 2209,
                "Keep Room.java below the post-extraction compatibility-facade ceiling");
        assertFalse(source.contains("prepareStatement("), "Database statements belong in collaborators");
        assertFalse(source.matches("(?s).*\"(?:SELECT|INSERT|UPDATE|DELETE) .*"));
    }

    @Test
    void managerOwnedStateIsNotDuplicatedBackIntoRoom() throws Exception {
        String source = Files.readString(ROOM_SOURCE);

        assertFalse(source.contains("private final Set<Game> games;"));
        assertFalse(source.contains("private boolean promoted;"));
        assertFalse(source.contains("private RoomPromotion promotion;"));
        assertFalse(source.contains("private boolean youtubeEnabled"));
        assertFalse(source.contains("private final Object wiredSettingsLock"));
    }
}
