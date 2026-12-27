package polaris.hotel.rooms;

import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.users.UserItem;

/** What placing a storage chest from the inventory does to it. */
final class RoomChestPlacement {
    private RoomChestPlacement() {}

    /**
     * A chest that answers wired arrives locked, so nothing in the new room pays from it before its owner says so.
     * Moving it, or loading its room, leaves the lock as it is.
     */
    static void lockWiredChest(UserItem item) {
        if (!(item instanceof InteractionWiredChest chest) || !chest.answersWired()) return;
        if (chest.getContents().isLocked()) return;

        chest.getContents().setLocked(true);
        chest.persistContents();
    }
}
