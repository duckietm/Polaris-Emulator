package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GiveRoomAdRconTest {
    private static GiveRoomAd.GiveRoomAdJSON payload() {
        GiveRoomAd.GiveRoomAdJSON json = new GiveRoomAd.GiveRoomAdJSON();
        json.user_id = 1;
        json.room_id = 10;
        json.title = "Game winner party";
        return json;
    }

    @Test
    void needsAUserRoomAndTitle() {
        assertNull(GiveRoomAd.check(payload()));

        GiveRoomAd.GiveRoomAdJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveRoomAd.check(json));

        json = payload();
        json.room_id = 0;
        assertEquals("invalid room", GiveRoomAd.check(json));

        json = payload();
        json.title = " ";
        assertEquals("invalid title", GiveRoomAd.check(json));
        json.title = "t".repeat(65);
        assertEquals("invalid title", GiveRoomAd.check(json));

        json = payload();
        json.description = "d".repeat(65);
        assertEquals("invalid description", GiveRoomAd.check(json));
    }

    @Test
    void givesOneToTwelveAdsOfTwoHours() {
        GiveRoomAd.GiveRoomAdJSON json = payload();
        json.amount = 12;
        assertNull(GiveRoomAd.check(json));
        json.amount = 0;
        assertEquals("invalid amount", GiveRoomAd.check(json));
        json.amount = 13;
        assertEquals("amount exceeds rcon grant ceiling", GiveRoomAd.check(json));
        assertEquals(7200, GiveRoomAd.AD_SECONDS);
    }

    @Test
    void onlyForARoomTheUserMayAdvertiseAndPersistsAnExtension() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRoomAd.java"));

        assertTrue(source.contains("room.getOwnerId() != json.user_id && !room.getRights().contains(json.user_id)"));
        assertTrue(source.contains("getWordFilter().filter("), "the hotel-wide text must be word-filtered");
        assertTrue(source.contains("promotion.needsUpdate = true;"), "extra time must reach the database");
        assertTrue(source.contains("NewNavigatorEventCategoriesComposer.CATEGORIES"), "only real categories");
    }
}
