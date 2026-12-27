package polaris.messages.incoming.rooms.promotions;

import java.util.ArrayList;
import java.util.List;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.outgoing.rooms.promotions.RoomAdErrorComposer;

/**
 * The texts of a room event as players write them: the sizes of the official event window and the notice it shows at
 * a field whose words were filtered. RCON and wired events keep their own, older limits.
 */
final class RoomEventText {
    static final int MAX_NAME_LENGTH = 25;
    static final int MAX_DESCRIPTION_LENGTH = 100;

    static final int ERROR_NAME_FILTERED = 0;
    static final int ERROR_DESCRIPTION_FILTERED = 1;

    private RoomEventText() {}

    static String name(String sent) {
        return RoomItemInputGuard.trimToMax(sent, MAX_NAME_LENGTH);
    }

    static String description(String sent) {
        return RoomItemInputGuard.trimToMax(sent, MAX_DESCRIPTION_LENGTH);
    }

    /** A longer text the event already had (an older or an RCON event) stays whole while it is not changed. */
    static String kept(String sent, String current, String trimmed) {
        return sent != null && current != null && sent.trim().equals(current.trim()) ? current : trimmed;
    }

    /** One notice per field the word filter changed, with the text the event got instead. */
    static List<RoomAdErrorComposer> notices(String name, String filteredName, String text, String filteredText) {
        List<RoomAdErrorComposer> notices = new ArrayList<>(2);
        if (!name.equals(filteredName)) {
            notices.add(new RoomAdErrorComposer(ERROR_NAME_FILTERED, filteredName));
        }
        if (!text.equals(filteredText)) {
            notices.add(new RoomAdErrorComposer(ERROR_DESCRIPTION_FILTERED, filteredText));
        }
        return notices;
    }
}
