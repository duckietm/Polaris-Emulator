package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** A second, shorter room ban used to replace a longer one: a kick-ban could shorten a permanent ban to an hour. */
class RoomBanOutlastTest {
    private static final int PERMANENT = Integer.MAX_VALUE;

    @Test
    void aLongerBanIsKept() {
        Map<Integer, RoomBan> bans = new Int2ObjectOpenHashMap<>();
        bans.put(7, new RoomBan(1, 7, "bob", PERMANENT));

        assertTrue(RoomModerationService.outlasts(bans, new RoomBan(1, 7, "bob", 1_000)));
        assertTrue(RoomModerationService.outlasts(bans, new RoomBan(1, 7, "bob", PERMANENT)));
    }

    @Test
    void aLongerNewBanOrAFirstBanIsWritten() {
        Map<Integer, RoomBan> bans = new Int2ObjectOpenHashMap<>();
        bans.put(7, new RoomBan(1, 7, "bob", 1_000));

        assertFalse(RoomModerationService.outlasts(bans, new RoomBan(1, 7, "bob", 2_000)));
        assertFalse(RoomModerationService.outlasts(bans, new RoomBan(1, 8, "eve", 1_000)));
        assertFalse(RoomModerationService.outlasts(null, new RoomBan(1, 8, "eve", 1_000)));
    }

    @Test
    void aPermanentBanStillEndsInTheFutureAfter2028() {
        int afterJanuary2028 = 1_900_000_000;
        int permanent = RoomManager.RoomBanTypes.RWUAM_BAN_USER_PERM.duration;

        assertTrue(RoomModerationService.banEnd(afterJanuary2028, permanent) > afterJanuary2028);
        assertTrue(RoomModerationService.banEnd(1_700_000_000, 3600) == 1_700_003_600);
    }

    @Test
    void theLoaderKeepsTheLongestBanOfAUser() throws Exception {
        String loader = Files.readString(Path.of("src/main/java/polaris/hotel/rooms/RoomBanLoader.java"));

        assertTrue(loader.contains("ORDER BY room_bans.ends DESC"), "the longest ban must be read first");
    }
}
