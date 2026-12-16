package polaris.messages.incoming.rooms.items;

import java.util.regex.Pattern;

public final class RoomItemInputGuard {
    public static final int MAX_CUSTOM_VALUE_PAIRS = 20;
    public static final int MAX_CUSTOM_KEY_LENGTH = 64;
    public static final int MAX_CUSTOM_VALUE_LENGTH = 512;
    public static final int MAX_LOOK_LENGTH = 512;
    public static final int MAX_YOUTUBE_PLAYLIST_ID_LENGTH = 128;
    public static final int MAX_STICKY_POLE_COMMANDS = 10;
    public static final int MAX_STICKY_POLE_COMMAND_LENGTH = 255;
    public static final int MAX_WALL_POSITION_LENGTH = 32;
    public static final int MAX_PROMOTION_TITLE_LENGTH = 64;
    public static final int MAX_PROMOTION_DESCRIPTION_LENGTH = 64;

    private static final Pattern WALL_POSITION_PATTERN =
            Pattern.compile("^:w=-?\\d{1,3},-?\\d{1,3} l=-?\\d{1,4},-?\\d{1,4} [lr]$");
    private static final Pattern FIGURE_PATTERN =
            Pattern.compile("^[a-z]{2,3}-\\d{1,9}(-\\d{1,9})*(\\.[a-z]{2,3}-\\d{1,9}(-\\d{1,9})*)*$");

    private RoomItemInputGuard() {}

    public static boolean isPositiveId(int id) {
        return id > 0;
    }

    /**
     * The inventory id behind an id the client sent. Furni that came out of a gift is listed with its id
     * negated (UserItem#getGiftAdjustedId) and the client sends it back that way, as AIR does; the inventory
     * stores it under the positive id. 0 for an id that has no positive form.
     */
    public static int inventoryItemId(int wireId) {
        return wireId == Integer.MIN_VALUE ? 0 : Math.abs(wireId);
    }

    public static boolean isValidFigure(String figure) {
        return figure != null
                && !figure.isEmpty()
                && figure.length() <= MAX_LOOK_LENGTH
                && FIGURE_PATTERN.matcher(figure).matches();
    }

    public static boolean isValidWallPosition(String position) {
        return position != null
                && position.length() <= MAX_WALL_POSITION_LENGTH
                && WALL_POSITION_PATTERN.matcher(position).matches();
    }

    public static boolean isValidCustomValueCount(int count) {
        return count > 0 && count % 2 == 0 && count / 2 <= MAX_CUSTOM_VALUE_PAIRS;
    }

    public static String trimToMax(String value, int maxLength) {
        if (value == null) {
            return "";
        }

        String trimmed = value.trim();
        return trimmed.length() > maxLength ? trimmed.substring(0, maxLength) : trimmed;
    }

    public static boolean isValidGender(String gender) {
        return "m".equalsIgnoreCase(gender) || "f".equalsIgnoreCase(gender);
    }

    public static Integer parseInt(String value) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException _) {
            return null;
        }
    }

    public static Short parseShort(String value) {
        try {
            return Short.parseShort(value);
        } catch (NumberFormatException _) {
            return null;
        }
    }
}
