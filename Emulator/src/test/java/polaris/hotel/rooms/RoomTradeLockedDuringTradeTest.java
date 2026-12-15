package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** A trade lock given while the window is open stops that trade: only starting a trade checked it. */
class RoomTradeLockedDuringTradeTest {
    @Test
    void confirmEndsTheTradeWhenAParticipantIsTradeLocked() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/hotel/rooms/RoomTrade.java"));
        int confirm = source.indexOf("public synchronized void confirm(User trader)");
        int check = source.indexOf("if (this.hasTradeLockedUser()) {", confirm);
        int stop = source.indexOf("this.stopTrade(trader);", check);
        int confirmed = source.indexOf("user.confirm();", confirm);

        assertTrue(confirm > -1 && check > confirm, "confirm checks the trade lock");
        assertTrue(stop > check && stop < confirmed, "a locked participant ends the trade before anyone confirms");
        assertTrue(source.contains("!tradeUser.getUserStats().allowTrade()"), "the lock is the user's trade flag");
    }
}
