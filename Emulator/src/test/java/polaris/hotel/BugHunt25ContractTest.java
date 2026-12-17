package polaris.hotel;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Offline club gifts, the staff pickup prompt, votes and respects from several users at once. */
class BugHunt25ContractTest {

    private static final Path MAIN = Path.of("src/main/java/polaris");

    private static String source(String file) throws Exception {
        return Files.readString(MAIN.resolve(file)).replaceAll("\\s+", " ");
    }

    @Test
    void anOfflineClubGiftOnlyExtendsARunningSubscription() throws Exception {
        String gift = source("messages/incoming/catalog/CatalogBuyItemAsGiftEvent.java");

        assertTrue(gift.contains("AND timestamp_start + duration > ? ORDER BY id DESC LIMIT 1"));
        assertTrue(gift.contains("select.setInt(3, now);"));
        assertTrue(gift.contains("insert.setInt(3, now);"));
    }

    @Test
    void staffPickupAsksBeforeItTakesTheFurniOver() throws Exception {
        String pickup = source("messages/incoming/rooms/items/RoomPickupItemEvent.java");
        int takeOverDecided = pickup.indexOf("boolean takeOver =");
        int asked = pickup.indexOf("if (this.askToConfirm(item, confirmed)) return;", takeOverDecided);
        int ownerChanged = pickup.indexOf("if (takeOver) item.setUserId(");

        assertTrue(takeOverDecided > 0 && asked > takeOverDecided && ownerChanged > asked);
    }

    @Test
    void votesAndRespectsCountUnderALock() throws Exception {
        assertTrue(source("hotel/rooms/RoomManager.java")
                .contains("synchronized (room) { room.setScore(room.getScore() + 1); }"));
        assertTrue(source("hotel/users/User.java")
                .contains("synchronized (target.getUserStats()) { target.getUserStats().respectPointsReceived++; }"));
    }
}
