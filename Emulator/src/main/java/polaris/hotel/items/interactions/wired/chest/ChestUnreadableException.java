package polaris.hotel.items.interactions.wired.chest;

/** A chest's row or furni could not be read: what it holds is unknown, which is not the same as empty. */
final class ChestUnreadableException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    ChestUnreadableException(int chestId, Throwable cause) {
        super("Wired chest " + chestId + " could not be read", cause);
    }
}
