package polaris.hotel.rooms;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;

/** An exception while exchanging the items ends the trade and hands the offers back. */
class RoomTradeFailureRecoveryTest {

    @Test
    void anExceptionBeforeTheCommitReturnsTheItemsAndStopsTheTrade() {
        User one = mock(User.class, RETURNS_DEEP_STUBS);
        User two = mock(User.class, RETURNS_DEEP_STUBS);
        Room room = mock(Room.class);
        RoomTrade trade = spy(new RoomTrade(one, two, room));
        trade.getRoomTradeUsers().getFirst().addItem(mock(UserItem.class));
        doThrow(new IllegalStateException("boom")).when(trade).tradeItems();

        trade.finishTrade();

        verify(one.getInventory().getItemsComponent()).addItems(anyCollection());
        verify(two.getInventory().getItemsComponent()).addItems(anyCollection());
        verify(room).stopTrade(trade);
    }

    @Test
    void aCancelledTradeTellsOnlyTheOffererToReloadTheInventory() {
        User one = mock(User.class, RETURNS_DEEP_STUBS);
        User two = mock(User.class, RETURNS_DEEP_STUBS);
        GameClient clientOne = mock(GameClient.class);
        GameClient clientTwo = mock(GameClient.class);
        when(one.getClient()).thenReturn(clientOne);
        when(two.getClient()).thenReturn(clientTwo);
        RoomTrade trade = spy(new RoomTrade(one, two, mock(Room.class)));
        trade.getRoomTradeUsers().getFirst().addItem(mock(UserItem.class));
        doNothing().when(trade).updateWindow();
        doNothing().when(trade).sendMessageToUsers(any());

        trade.stopTrade(two);

        InOrder order = inOrder(one.getInventory().getItemsComponent(), clientOne);
        order.verify(one.getInventory().getItemsComponent()).addItems(anyCollection());
        order.verify(clientOne).sendResponse(any(InventoryRefreshComposer.class));
        verify(clientTwo, never()).sendResponse(any(InventoryRefreshComposer.class));
    }
}
