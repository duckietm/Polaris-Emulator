package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredErrorLogs;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;

/**
 * The runtime errors of the official boxes ({@code room.error.wired.*}): the wired error bubble other boxes send, at
 * most once per {@link #INTERVAL_MS} per room and key, to the users with rights in the room (too many group
 * invitations: to the room's owner). Each bubble also counts on the wired monitor, whose rows 9 to 12 these are
 * ({@link #monitorRows}).
 */
public final class WiredRuntimeErrors {
    static final long INTERVAL_MS = 20_000L;
    private static final Map<String, Occurrences> OCCURRENCES = new ConcurrentHashMap<>();

    /** The monitor's rows after Habbo's variable fx limit (id 8), in Habbo's order. */
    private static final List<MonitorRow> MONITOR = List.of(
            new MonitorRow(
                    9,
                    "GROUP_INVITATION_LIMIT",
                    WiredErrorLogs.CATEGORY_WARNING,
                    WiredGroupMembership.INVITATION_LIMIT_ERROR),
            new MonitorRow(
                    10, "CAMERA_NOT_CONTROLLED", WiredErrorLogs.CATEGORY_WARNING, WiredCinematic.NOT_CONTROLLED_ERROR),
            new MonitorRow(
                    11, "CINEMATIC_SPEECH_LIMIT", WiredErrorLogs.CATEGORY_WARNING, WiredCinematic.SPEECH_LIMIT_ERROR),
            new MonitorRow(
                    12,
                    "TRAX_PACK_NOT_IN_ROOM",
                    WiredErrorLogs.CATEGORY_ERROR,
                    WiredTraxSounds.PACK_NOT_IN_ROOM_ERROR));

    private record MonitorRow(int errorId, String name, String category, String key) {}

    /** How often an error counted since the monitor was cleared, and when it last did. */
    private record Occurrences(int count, long lastNanos, long lastAtMs) {}

    private WiredRuntimeErrors() {}

    /** Sends {@code key} (without {@code room.error.wired.}) and counts it; false when held back. */
    public static boolean send(Room room, String key) {
        if (room == null || key == null) return false;
        long now = System.nanoTime();
        boolean[] due = {false};
        OCCURRENCES.compute(slot(room, key), (_, last) -> {
            if (last != null && now - last.lastNanos() < INTERVAL_MS * 1_000_000L) return last;
            due[0] = true;
            return new Occurrences(last == null ? 1 : last.count() + 1, now, System.currentTimeMillis());
        });
        if (!due[0]) return false;
        boolean ownerOnly = WiredGroupMembership.INVITATION_LIMIT_ERROR.equals(key);
        Map<String, String> keys = new HashMap<>();
        keys.put("image", "${image.library.url}album1584/" + (ownerOnly ? "WIRD0.png" : "WIRD2.png"));
        keys.put("message", "${room.error.wired." + key + "}");
        BubbleAlertComposer composer = new BubbleAlertComposer("wired.error", keys);
        for (User user : room.getUsers()) {
            if (user == null || user.getClient() == null) continue;
            if (ownerOnly ? user.getUserInfo().getId() == room.getOwnerId() : room.hasRights(user)) {
                user.getClient().sendResponse(composer);
            }
        }
        return true;
    }

    /** {@code rows}, the monitor's list, with these errors behind Habbo's rows and before the hotel's own. */
    public static List<WiredErrorLogs.Row> monitorRows(Room room, List<WiredErrorLogs.Row> rows, long now) {
        List<WiredErrorLogs.Row> all = new ArrayList<>(rows);
        int at = 0;
        while (at < all.size() && all.get(at).errorId() < WiredErrorLogs.FIRST_OWN_ERROR_ID) at++;
        for (MonitorRow row : MONITOR) {
            Occurrences seen = OCCURRENCES.get(slot(room, row.key()));
            int count = seen == null ? 0 : seen.count();
            long ago = count > 0 ? Math.max(0L, now - seen.lastAtMs()) : -1L;
            all.add(at++, new WiredErrorLogs.Row(row.errorId(), row.name(), row.category(), count, ago));
        }
        return all;
    }

    /** The monitor was cleared: the counts start over, an error held back stays held back. */
    public static void clearMonitor(Room room) {
        if (room == null) return;
        String prefix = room.getId() + ":";
        OCCURRENCES.replaceAll(
                (slot, seen) -> slot.startsWith(prefix) ? new Occurrences(0, seen.lastNanos(), seen.lastAtMs()) : seen);
    }

    /** Forgets the room's errors (tests, room unload). */
    static void clear(Room room) {
        if (room != null) OCCURRENCES.keySet().removeIf(slot -> slot.startsWith(room.getId() + ":"));
    }

    private static String slot(Room room, String key) {
        return room.getId() + ":" + key;
    }
}
