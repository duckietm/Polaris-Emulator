package polaris.hotel.wheel;

// Per-user spin balance. freeSpins resets daily (lazy, on access); extraSpins persist.
public class WheelUserState {
    public int freeSpins;
    public int extraSpins;
    public int lastReset; // day index (unix / 86400) of the last daily reset
    /** The stored row could not be read: this state holds no spins and must never be written over the row. */
    boolean unread;

    public int totalSpins() {
        return this.freeSpins + this.extraSpins;
    }
}
