package polaris.hotel.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class CameraPhotoDataTest {
    private static final String STANDARD = "{\"t\":%timestamp%, \"u\":\"%id%\", \"s\":%room_id%, \"w\":\"%url%\"}";
    private static final String URL = "http://hotel/camera/12_1700.png";

    @Test
    void theStandardTemplateGetsThePhotographersName() {
        String filled = CameraPhotoData.fill(STANDARD, 1700, 7, URL, 12, "Bo\"b");
        JsonObject data = JsonParser.parseString(filled).getAsJsonObject();

        assertEquals("Bo\"b", data.get("n").getAsString());
        assertEquals(7, data.get("s").getAsInt());
        assertEquals(1700, data.get("t").getAsInt());
        assertEquals("%id%", data.get("u").getAsString());
        assertEquals(URL, data.get("w").getAsString());
        assertEquals(12, CameraPhotoData.photographerId(filled));
    }

    @Test
    void aTemplateWithItsOwnNameIsLeftAlone() {
        assertEquals(
                "{\"by\":\"Bob\",\"id\":12}",
                CameraPhotoData.fill("{\"by\":\"%username%\",\"id\":%user_id%}", 1, 2, URL, 12, "Bob"));
        assertEquals("{\"n\":\"x\"}", CameraPhotoData.fill("{\"n\":\"x\"}", 1, 2, URL, 12, "Bob"));
        assertEquals("{\"n\":\"Bob\"}", CameraPhotoData.fill("{}", 1, 2, URL, 12, "Bob"));
        assertEquals("", CameraPhotoData.fill("", 1, 2, URL, 12, "Bob"));
        assertEquals("", CameraPhotoData.fill(null, 1, 2, URL, 12, null));
    }

    @Test
    void thePhotographerIsReadFromTheFileName() {
        assertEquals(42, CameraPhotoData.photographerId("{\"w\":\"https:\\/\\/hotel\\/camera\\/42_1700_small.png\"}"));
        assertEquals(0, CameraPhotoData.photographerId("{\"w\":\"https://hotel/photo.png\"}"));
        assertEquals(0, CameraPhotoData.photographerId("{\"w\":\"https://hotel/9999999999_1.png\"}"));
        assertEquals(0, CameraPhotoData.photographerId(null));
    }
}
