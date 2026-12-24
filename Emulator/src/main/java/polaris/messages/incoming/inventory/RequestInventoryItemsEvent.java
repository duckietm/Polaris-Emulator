package polaris.messages.incoming.inventory;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTrade;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.InventoryItemsComposer;

public class RequestInventoryItemsEvent extends MessageHandler {
    private static final int FRAGMENT_SIZE = 1000;

    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        Int2ObjectMap<UserItem> owned = user.getInventory().getItemsComponent().getItems();
        Int2ObjectMap<UserItem> all;
        synchronized (owned) {
            all = new Int2ObjectOpenHashMap<>(owned);
        }
        addOfferedItems(user, all);

        if (all.isEmpty()) {
            this.client.sendResponse(new InventoryItemsComposer(0, 1, new Int2ObjectOpenHashMap<>()));
            return;
        }

        int totalFragments = (all.size() + FRAGMENT_SIZE - 1) / FRAGMENT_SIZE;
        int fragmentNumber = 1;
        Int2ObjectMap<UserItem> items = new Int2ObjectOpenHashMap<>();

        for (Int2ObjectMap.Entry<UserItem> itemEntry : all.int2ObjectEntrySet()) {
            items.put(itemEntry.getIntKey(), itemEntry.getValue());

            if (items.size() == FRAGMENT_SIZE) {
                this.client.sendResponse(new InventoryItemsComposer(fragmentNumber++, totalFragments, items));
                items = new Int2ObjectOpenHashMap<>();
            }
        }

        if (!items.isEmpty()) {
            this.client.sendResponse(new InventoryItemsComposer(fragmentNumber, totalFragments, items));
        }
    }

    /**
     * The items on the user's side of an open trade still belong to them. Left out of the list, the client dropped them
     * and an item taken back from the trade stayed invisible until the next reload.
     */
    static void addOfferedItems(User user, Int2ObjectMap<UserItem> items) {
        Room room = user.getUserInfo() == null ? null : user.getUserInfo().getCurrentRoom();
        RoomTrade trade = room == null ? null : room.getActiveTradeForUser(user);
        if (trade == null) return;

        for (UserItem item : trade.offeredItems(user)) {
            items.put(item.getId(), item);
        }
    }
}
