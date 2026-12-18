package polaris.hotel.wiredui;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * The checks of a Wired UI configuration save (AIR {@code wired.ui.error.<code>}; the client limits what can be
 * typed, but every check is the server's). The furni, rights and wired-enabled checks (7, 6, 9) are made by the
 * caller, which has the room.
 */
public final class WiredUIValidator {
    public static final int OK = 0;
    public static final int TYPE_MISMATCH = 1;
    public static final int TITLE_TOO_LONG = 2;
    public static final int BODY_TOO_LONG = 3;
    public static final int BUTTON_TOO_LONG = 4;
    public static final int GROUP_TOO_LONG = 5;
    public static final int NO_PERMISSION = 6;
    public static final int FURNI_GONE = 7;
    /**
     * Not sent: AIR's "text unchanged". A dialog may be saved with an empty message (its title and buttons are
     * enough), so no save is refused with it.
     */
    public static final int TEXT_UNCHANGED = 8;

    public static final int WIRED_DISABLED = 9;
    public static final int GROUP_INVALID = 10;
    public static final int KEYS_INVALID = 19;
    public static final int IDENTIFIER_INVALID = 23;
    public static final int IDENTIFIER_TAKEN = 24;
    public static final int OPTION_COUNT = 25;
    public static final int OPTION_ID_INVALID = 26;
    public static final int OPTION_ID_DUPLICATE = 27;
    public static final int OPTION_TEXT_INVALID = 28;

    static final int MAX_TITLE = 80;
    static final int MAX_BODY = 2000;
    static final int MAX_BUTTON = 40;
    static final int MAX_GROUP = 64;
    static final int MAX_OPTIONS = 20;
    static final int MAX_OPTION_TEXT = 120;

    private static final Pattern GROUP = Pattern.compile("^[a-z0-9_]*$");
    private static final Pattern IDENTIFIER = Pattern.compile("^[a-z0-9_]{1,40}$");
    private static final Pattern OPTION_ID = Pattern.compile("^[a-z0-9_]{0,40}$");

    private WiredUIValidator() {}

    /**
     * The error code of saving {@code data} on a furni of {@code furniType}, or {@link #OK}.
     *
     * @param identifierTaken whether another cutscene window in the room already uses an identifier
     */
    public static int validate(WiredUIData data, int furniType, Predicate<String> identifierTaken) {
        if (data == null || data.type() != furniType || !WiredUIType.isSupported(furniType)) return TYPE_MISMATCH;
        if (length(data.title()) > MAX_TITLE) return TITLE_TOO_LONG;

        if (furniType != WiredUIType.CUTSCENE) {
            if (length(data.windowGroup()) > MAX_GROUP) return GROUP_TOO_LONG;
            if (!GROUP.matcher(data.windowGroup()).matches()) return GROUP_INVALID;
        }

        return switch (furniType) {
            case WiredUIType.KEYBOARD -> validateKeys(data);
            case WiredUIType.CUTSCENE -> validateCutscene(data, identifierTaken);
            default -> validateDialog(data);
        };
    }

    private static int validateDialog(WiredUIData data) {
        if (length(data.body()) > MAX_BODY) return BODY_TOO_LONG;
        if (length(data.primaryLabel()) > MAX_BUTTON) return BUTTON_TOO_LONG;
        if (data.hasSecondary() && length(data.secondaryLabel()) > MAX_BUTTON) return BUTTON_TOO_LONG;
        return OK;
    }

    private static int validateKeys(WiredUIData data) {
        if (data.oversized || data.keys.length == 0) return KEYS_INVALID;
        Set<Integer> seen = new HashSet<>();
        for (int key : data.keys) {
            if (!WiredUIKeys.isSupported(key) || !seen.add(key)) return KEYS_INVALID;
        }
        return OK;
    }

    private static int validateCutscene(WiredUIData data, Predicate<String> identifierTaken) {
        if (!IDENTIFIER.matcher(data.identifier()).matches()) return IDENTIFIER_INVALID;
        if (identifierTaken != null && identifierTaken.test(data.identifier())) return IDENTIFIER_TAKEN;

        List<WiredUIOption> options = data.options;
        if (data.oversized || options.isEmpty() || options.size() > MAX_OPTIONS) return OPTION_COUNT;
        for (WiredUIOption option : options) {
            if (!OPTION_ID.matcher(option.id()).matches()) return OPTION_ID_INVALID;
        }
        Set<String> ids = new HashSet<>();
        for (String id : WiredUIInputs.optionInputNames(options)) {
            if (!ids.add(id)) return OPTION_ID_DUPLICATE;
        }
        for (WiredUIOption option : options) {
            String text = option.text();
            if (text.isBlank()
                    || length(text) > MAX_OPTION_TEXT
                    || text.indexOf('\n') >= 0
                    || text.indexOf('\r') >= 0) {
                return OPTION_TEXT_INVALID;
            }
        }
        return OK;
    }

    /** Length in characters as the client counts them (code points). */
    private static int length(String value) {
        return value == null ? 0 : value.codePointCount(0, value.length());
    }
}
