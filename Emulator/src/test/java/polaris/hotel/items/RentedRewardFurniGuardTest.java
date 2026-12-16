package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * A rented or Builders Club reward box or crackable is not the player's to cash in: opening or cracking one minted a
 * permanent collectible, reward furni or subscription. The same rule as seeds, mystery boxes and FX boxes.
 */
class RentedRewardFurniGuardTest {

    private static String read(String path) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/" + path)).replaceAll("\\s+", " ");
    }

    @Test
    void aRentedOrBuildersClubRewardBoxIsRefused() throws Exception {
        String source = read("messages/incoming/collectibles/OpenCollectibleRewardBoxEvent.java");

        assertTrue(source.contains(
                "|| box.hasRentPeriod() || box.isTemporary() || BuildersClubRoomSupport.isTrackedItem(box.getId())"));
    }

    @Test
    void aRentedOrBuildersClubCrackableDoesNotCrack() throws Exception {
        String source = read("hotel/items/interactions/InteractionCrackable.java");

        assertTrue(source.contains(
                "if (this.hasRentPeriod() || BuildersClubRoomSupport.isTrackedItem(this.getId())) return;"));
        assertTrue(source.indexOf("BuildersClubRoomSupport.isTrackedItem(this.getId())")
                < source.indexOf("getCrackableData(this.getBaseItem().getId())"));
    }
}
