package polaris.hotel.wiredui;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * The keys of the keyboard window (AIR key table): digits, letters, Enter, Space and the arrows, by Flash
 * {@code keyCode}. T (84) is the chat shortcut and never a wired key. While WASD is bound, W/A/S/D drive the arrows,
 * so they send the arrow inputs and never {@code key_w} etc.
 */
public final class WiredUIKeys {
    public static final int ENTER = 13;
    public static final int SPACE = 32;
    public static final int LEFT = 37;
    public static final int UP = 38;
    public static final int RIGHT = 39;
    public static final int DOWN = 40;
    /** The chat shortcut. */
    public static final int CHAT_KEY = 84;

    private WiredUIKeys() {}

    /** Whether the window can offer the key. */
    public static boolean isSupported(int keyCode) {
        return inputName(keyCode) != null;
    }

    /** The input name a key sends ({@code key_a}, {@code key_1}, {@code key_space}, ...); null for any other code. */
    public static String inputName(int keyCode) {
        if (keyCode == CHAT_KEY) return null;
        if ((keyCode >= 'A' && keyCode <= 'Z') || (keyCode >= '0' && keyCode <= '9')) {
            return "key_" + Character.toLowerCase((char) keyCode);
        }
        return switch (keyCode) {
            case ENTER -> "key_enter";
            case SPACE -> "key_space";
            case LEFT -> "key_left";
            case UP -> "key_up";
            case RIGHT -> "key_right";
            case DOWN -> "key_down";
            default -> null;
        };
    }

    /** The arrow a WASD key stands for while WASD is bound; any other key unchanged. */
    static int arrowKey(int keyCode) {
        return switch (keyCode) {
            case 'W' -> UP;
            case 'A' -> LEFT;
            case 'S' -> DOWN;
            case 'D' -> RIGHT;
            default -> keyCode;
        };
    }

    /**
     * The input names a keyboard window can send: its keys. While WASD is bound, W/A/S/D only drive the arrows the
     * window has, so a stored W, A, S or D is no input of its own.
     */
    static Set<String> inputNames(int[] keys, boolean bindWasd) {
        Set<String> names = new LinkedHashSet<>();
        if (keys == null) return names;
        for (int key : keys) {
            if (bindWasd && arrowKey(key) != key) continue;
            String name = inputName(key);
            if (name != null) names.add(name);
        }
        return names;
    }
}
