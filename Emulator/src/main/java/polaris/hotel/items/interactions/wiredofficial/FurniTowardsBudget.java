package polaris.hotel.items.interactions.wiredofficial;

import java.util.Map;
import java.util.WeakHashMap;
import polaris.hotel.rooms.Room;

/**
 * How much searching the Move Furni Towards boxes of one room may do in half a second. Furni beyond it stay where they
 * are that run and are the first of the next one, so a room full of them cannot hold up the room.
 */
final class FurniTowardsBudget {
    static final int CAPACITY = 600_000;
    static final long WINDOW_NANOS = 500_000_000L;

    private static final Map<Room, FurniTowardsBudget> ROOMS = new WeakHashMap<>();

    private long windowStart;
    private int spent;
    private boolean started;

    static FurniTowardsBudget of(Room room) {
        synchronized (ROOMS) {
            return ROOMS.computeIfAbsent(room, _ -> new FurniTowardsBudget());
        }
    }

    synchronized boolean isSpent(long now) {
        if (!this.started || now - this.windowStart >= WINDOW_NANOS) {
            this.started = true;
            this.windowStart = now;
            this.spent = 0;
        }
        return this.spent >= CAPACITY;
    }

    synchronized void spend(int work) {
        this.spent += work;
    }
}
