package polaris.hotel.wiredofficial;

import polaris.hotel.items.interactions.wired.triggers.WiredTriggerUserClicksUser;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.core.WiredManager;

/**
 * One unit click, two packets: the renderer sends ClickUser (10020) on every unit click and the client also sends
 * WiredUserSelected (3122) when the room routes unit clicks through the server. Whichever arrives first for a clicker
 * and a clicked unit fires the Click User trigger and decides whether the normal menu is blocked; the other one, when
 * it comes within {@link #PAIR_WINDOW_MS} for the same pair, fires nothing and reuses that decision. A client that
 * sends only one of the two fires the trigger on every click, as before.
 *
 * <p>The last decision is kept on the clicker's unit (its cacheable map), so it leaves with the unit.
 */
public final class WiredUnitClicks {
    /** How long the second packet of one click may come after the first. */
    static final long PAIR_WINDOW_MS = 1_000L;

    static final String CACHE_KEY = "wired.click_user.last_click";

    /** Which packet reported the click. */
    public enum Packet {
        CLICK_USER,
        USER_SELECTED
    }

    /** What a click decided: whether this packet fired the trigger, and whether the normal menu is blocked. */
    public record Decision(boolean fired, boolean menuBlocked) {}

    /** The click as the first packet recorded it. */
    record Click(int clickedUnitId, long atMs, Packet packet, boolean menuBlocked, boolean paired) {}

    /** Fires the trigger for this click unless the other packet already did; see the class comment. */
    public static Decision click(Room room, RoomUnit clicker, RoomUnit clicked, Packet packet) {
        return click(room, clicker, clicked, packet, System.currentTimeMillis(), WiredUnitClicks::fire);
    }

    /**
     * The decision the other packet made for this pair within the window, consumed; null when there is none. Used for
     * units the packet does not fire the trigger for itself (3122 on a bot).
     */
    public static Decision reuse(RoomUnit clicker, RoomUnit clicked, Packet packet) {
        return reuse(clicker, clicked, packet, System.currentTimeMillis());
    }

    /** Fires the Click User trigger and tells whether it blocked the menu. */
    interface Firing {
        boolean fire(Room room, RoomUnit clicker, RoomUnit clicked);
    }

    static Decision click(Room room, RoomUnit clicker, RoomUnit clicked, Packet packet, long nowMs, Firing firing) {
        if (clicker == null || clicked == null) return new Decision(false, false);
        Decision reused = reuse(clicker, clicked, packet, nowMs);
        if (reused != null) return reused;

        boolean blocked = firing.fire(room, clicker, clicked);
        clicker.getCacheable().put(CACHE_KEY, new Click(clicked.getId(), nowMs, packet, blocked, false));
        return new Decision(true, blocked);
    }

    static Decision reuse(RoomUnit clicker, RoomUnit clicked, Packet packet, long nowMs) {
        if (clicker == null || clicked == null) return null;
        Object stored = clicker.getCacheable().get(CACHE_KEY);
        if (!(stored instanceof Click last)) return null;
        if (last.paired()
                || last.packet() == packet
                || last.clickedUnitId() != clicked.getId()
                || nowMs < last.atMs()
                || nowMs - last.atMs() > PAIR_WINDOW_MS) {
            return null;
        }
        clicker.getCacheable()
                .put(CACHE_KEY, new Click(last.clickedUnitId(), last.atMs(), last.packet(), last.menuBlocked(), true));
        return new Decision(false, last.menuBlocked());
    }

    private static boolean fire(Room room, RoomUnit clicker, RoomUnit clicked) {
        WiredManager.triggerUserClicksUser(room, clicker, clicked);
        return WiredTriggerUserClicksUser.consumeBlockMenuOpen(clicker);
    }

    private WiredUnitClicks() {}
}
