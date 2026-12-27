package polaris.hotel.camera;

import com.google.gson.JsonPrimitive;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** The data a photo furni carries: filling the {@code camera.extradata} template and reading who took the photo. */
public final class CameraPhotoData {
    private static final Pattern PHOTO_FILE = Pattern.compile("(?:^|[/\\\\\"])(\\d{1,10})_\\d+(?:_small)?\\.png");

    private CameraPhotoData() {}

    /**
     * Fills the template. The official photo data names the photographer in {@code n}: a template without that key and
     * without {@code %username%} gets it added. {@code s} stays the room id; the user id is in the file name.
     */
    public static String fill(
            String template, int timestamp, int roomId, String url, int photographerId, String photographer) {
        String name = new JsonPrimitive(photographer == null ? "" : photographer).toString();
        String filled = template == null ? "" : template;
        int end = filled.lastIndexOf('}');

        if (end > 0 && !filled.contains("\"n\"") && !filled.contains("%username%")) {
            String separator = filled.substring(0, end).trim().equals("{") ? "" : ",";
            filled = filled.substring(0, end) + separator + "\"n\":\"%username%\"" + filled.substring(end);
        }

        return filled.replace("%timestamp%", Integer.toString(timestamp))
                .replace("%room_id%", Integer.toString(roomId))
                .replace("%url%", url)
                .replace("%user_id%", Integer.toString(photographerId))
                .replace("%username%", name.substring(1, name.length() - 1));
    }

    /** The photographer's user id from the stored file name ({@code <userId>_<timestamp>.png}), or 0. */
    public static int photographerId(String extradata) {
        if (extradata == null) return 0;

        Matcher matcher = PHOTO_FILE.matcher(extradata);
        if (!matcher.find()) return 0;

        try {
            return Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException _) {
            return 0;
        }
    }
}
