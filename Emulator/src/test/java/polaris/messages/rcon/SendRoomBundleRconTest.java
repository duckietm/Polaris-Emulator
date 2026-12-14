package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.catalog.layouts.RoomBundleLayout.RoomBundleGrant;

class SendRoomBundleRconTest {
    private static String source() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/messages/rcon/SendRoomBundle.java"));
    }

    @Test
    void tellsTheCmsWhetherTheBundleWasGiven() throws Exception {
        String source = source();

        assertTrue(source.contains("\"not a room bundle page\""), "a page that is no room bundle must be refused");
        assertTrue(source.contains("USER_NOT_FOUND"), "a missing user must use the RCON missing-user status");
        assertTrue(
                source.contains("bundle.giveRoom(user, info.getId(), info.getUsername())"),
                "the answer must follow whether the room copy exists");
        assertTrue(source.contains("\"offline\""), "an offline gift must say so, as the other give commands do");
    }

    @Test
    void reachesOfflineUsers() throws Exception {
        assertTrue(source().contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
    }

    @Test
    void aDatabaseErrorIsASystemErrorAndTheKnownAnswersStay() {
        assertEquals(RCONMessage.STATUS_OK, SendRoomBundle.statusFor(RoomBundleGrant.GIVEN));
        assertEquals("", SendRoomBundle.messageFor(RoomBundleGrant.GIVEN, true));
        assertEquals("offline", SendRoomBundle.messageFor(RoomBundleGrant.GIVEN, false));
        assertEquals(RCONMessage.STATUS_ERROR, SendRoomBundle.statusFor(RoomBundleGrant.ROOM_LIMIT));
        assertEquals(
                "room bundle could not be given (room limit?)",
                SendRoomBundle.messageFor(RoomBundleGrant.ROOM_LIMIT, true));
        assertEquals(RCONMessage.STATUS_ERROR, SendRoomBundle.statusFor(RoomBundleGrant.NO_ROOM));
        assertEquals("room bundle could not be given", SendRoomBundle.messageFor(RoomBundleGrant.NO_ROOM, false));
        assertEquals(RCONMessage.SYSTEM_ERROR, SendRoomBundle.statusFor(RoomBundleGrant.FAILED));
        assertEquals("failed to give room bundle", SendRoomBundle.messageFor(RoomBundleGrant.FAILED, true));
    }
}
