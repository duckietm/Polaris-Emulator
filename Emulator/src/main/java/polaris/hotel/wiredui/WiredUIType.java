package polaris.hotel.wiredui;

import java.util.Locale;

/**
 * The window types of the official Wired UI furni (AIR {@code WiredUIData}). The client knows 0-3 and 5; 4 is
 * unused, and any other type is dropped by the client, so the server never offers it either.
 */
public final class WiredUIType {
    public static final int NOTIFICATION = 0;
    public static final int WARNING = 1;
    public static final int CONFIRMATION = 2;
    public static final int KEYBOARD = 3;
    public static final int CUTSCENE = 5;
    /** No window: a furni that is not a Wired UI furni. */
    public static final int NONE = -1;

    public static final String NOTIFICATION_INTERACTION = "wf_ui_notification";
    public static final String WARNING_INTERACTION = "wf_ui_warning";
    public static final String CONFIRMATION_INTERACTION = "wf_ui_confirmation";
    public static final String KEYBOARD_INTERACTION = "wf_ui_keyboard";
    public static final String CUTSCENE_INTERACTION = "wf_ui_cutscene_options";

    private WiredUIType() {}

    /** Whether the client can show this type. */
    public static boolean isSupported(int type) {
        return (type >= NOTIFICATION && type <= KEYBOARD) || type == CUTSCENE;
    }

    /** A dialog (notification, warning, confirmation): buttons and a title-bar close. */
    public static boolean isDialog(int type) {
        return type >= NOTIFICATION && type <= CONFIRMATION;
    }

    /** The window type a Wired UI furni's interaction stands for, or {@link #NONE}. */
    public static int forInteraction(String interaction) {
        if (interaction == null) return NONE;
        return switch (interaction.toLowerCase(Locale.ROOT)) {
            case NOTIFICATION_INTERACTION -> NOTIFICATION;
            case WARNING_INTERACTION -> WARNING;
            case CONFIRMATION_INTERACTION -> CONFIRMATION;
            case KEYBOARD_INTERACTION -> KEYBOARD;
            case CUTSCENE_INTERACTION -> CUTSCENE;
            default -> NONE;
        };
    }

    /** The first part of a window's input identifiers ({@code cutscene.<identifier>} for a cutscene). */
    public static String inputPrefix(int type, String cutsceneIdentifier) {
        return switch (type) {
            case NOTIFICATION -> "notification";
            case WARNING -> "warning";
            case CONFIRMATION -> "confirmation";
            case KEYBOARD -> "keyboard";
            case CUTSCENE -> "cutscene." + (cutsceneIdentifier == null ? "" : cutsceneIdentifier);
            default -> "";
        };
    }
}
