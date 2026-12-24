package polaris.messages.incoming.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomTrade;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/** What a user offers in an open trade stays in their inventory list. */
class InventoryListDuringTradeTest {

    @Test
    void offeredItemsAreInTheList() {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        RoomTrade trade = mock(RoomTrade.class);
        UserItem offered = mock(UserItem.class);
        when(offered.getId()).thenReturn(77);
        when(trade.offeredItems(user)).thenReturn(List.of(offered));
        when(user.getUserInfo().getCurrentRoom().getActiveTradeForUser(user)).thenReturn(trade);

        Int2ObjectOpenHashMap<UserItem> items = new Int2ObjectOpenHashMap<>();
        RequestInventoryItemsEvent.addOfferedItems(user, items);

        assertEquals(offered, items.get(77));
    }

    @Test
    void withoutARoomNothingIsAdded() {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getCurrentRoom()).thenReturn(null);

        Int2ObjectOpenHashMap<UserItem> items = new Int2ObjectOpenHashMap<>();
        RequestInventoryItemsEvent.addOfferedItems(user, items);

        assertTrue(items.isEmpty());
    }
}
