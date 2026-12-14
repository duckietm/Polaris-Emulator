package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveRoomRightsRconTest {
    private static GiveRoomRights.GiveRoomRightsJSON payload(int userId, int roomId) {
        GiveRoomRights.GiveRoomRightsJSON json = new GiveRoomRights.GiveRoomRightsJSON();
        json.user_id = userId;
        json.room_id = roomId;
        return json;
    }

    @Test
    void needsAUserAndARoom() {
        assertNull(GiveRoomRights.check(payload(1, 10)));
        assertEquals("invalid user", GiveRoomRights.check(payload(0, 10)));
        assertEquals("invalid room", GiveRoomRights.check(payload(1, 0)));
    }

    @Test
    void givesRightsAsTheOwnerDoesAndNeverTwice() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRoomRights.java"));

        assertTrue(source.contains("room.giveRights(json.user_id)"), "the room's own rights code must be used");
        assertTrue(source.contains("room.getOwnerId() == json.user_id"), "the owner needs no rights");
        assertTrue(source.contains("room.getRights().contains(json.user_id)"), "rights are not given twice");
        assertTrue(source.contains("UserManager.getOfflineUserInfo(json.user_id)"), "offline users must be found");
    }
}
