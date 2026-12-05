package polaris.hotel.rooms;

public enum RoomState {
    OPEN(0),
    LOCKED(1),
    PASSWORD(2),
    INVISIBLE(3),
    /** Only the owner's friends (and whoever has rights, and staff) may enter; the room stays listed. */
    FRIENDS_ONLY(7);

    private final int state;

    RoomState(int state) {
        this.state = state;
    }

    public int getState() {
        return this.state;
    }

    /** The state the client's door mode number stands for, or null for a number that is no door mode. */
    public static RoomState fromState(int state) {
        for (RoomState value : values()) {
            if (value.state == state) {
                return value;
            }
        }
        return null;
    }
}
