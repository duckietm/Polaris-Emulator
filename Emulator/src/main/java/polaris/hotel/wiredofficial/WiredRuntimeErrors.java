package polaris.hotel.wiredofficial;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;

/**
 * The runtime errors of the official boxes ({@code room.error.wired.*}): the wired error bubble other boxes send, to
 * the users with rights in the room, at most once per {@link #INTERVAL_MS} per room and key.
 */
public final class WiredRuntimeErrors {
    static final long INTERVAL_MS = 20_000L;
    private static final Map<String, Long> LAST_SENT = new ConcurrentHashMap<>();

    private WiredRuntimeErrors() {}

    /** Sends {@code key} (without {@code room.error.wired.}) to the room's builders; false when held back. */
    public static boolean send(Room room, String key) {
        if (room == null || key == null) return false;
        long now = System.nanoTime();
        String slot = room.getId() + ":" + key;
        boolean[] due = {false};
        LAST_SENT.compute(slot, (_, last) -> {
            if (last != null && now - last < INTERVAL_MS * 1_000_000L) return last;
            due[0] = true;
            return now;
        });
        if (!due[0]) return false;
        Map<String, String> keys = new HashMap<>();
        keys.put("image", "${image.library.url}album1584/WIRD2.png");
        keys.put("message", "${room.error.wired." + key + "}");
        BubbleAlertComposer composer = new BubbleAlertComposer("wired.error", keys);
        for (User user : room.getUsers()) {
            if (user != null && user.getClient() != null && room.hasRights(user)) {
                user.getClient().sendResponse(composer);
            }
        }
        return true;
    }

    /** Forgets the room's held-back errors (tests, room unload). */
    static void clear(Room room) {
        if (room != null) LAST_SENT.keySet().removeIf(slot -> slot.startsWith(room.getId() + ":"));
    }
}
