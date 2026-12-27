package polaris.hotel.items;

import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.users.UserItem;

/**
 * The lid of a storage chest whose owner lets wired move it ({@code wiredchests.settings.appearance.state.3}). Its place
 * is the furni's own state, {@code 0} closed and anything else open, so the wired that changes a furni's state moves
 * and saves it like any other. A chest with another appearance keeps ignoring that wired.
 */
public final class WiredChestLid {
    /** The appearance setting that hands the lid to wired. */
    public static final int STEERED_BY_WIRED = 3;

    /** Closed and open. How full an open coin chest looks follows from its coins, not from its state. */
    public static final int STATE_COUNT = 2;

    private WiredChestLid() {}

    public static boolean isSteeredByWired(UserItem item) {
        return item instanceof InteractionWiredChest chest
                && chest.getContents().getAppearanceState() == STEERED_BY_WIRED;
    }

    public static boolean isOpen(UserItem chest) {
        String state = chest.getExtradata();
        return state != null && !state.isBlank() && !"0".equals(state.trim());
    }
}
