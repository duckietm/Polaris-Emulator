package polaris.hotel.items.interactions.wired.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.database.ReadRetries;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.rooms.items.ChestUpgradeCapacityEvent;
import polaris.messages.outgoing.MessageComposer;

/** A chest whose row or furni cannot be read is unknown, not empty: nothing is saved over it, and it is read again. */
class ChestUnreadTest {
    private static final int CHEST = 60;
    private static final int OWNER = 2;

    private final FailingStore store = new FailingStore();
    private ChestStore previousStore;
    private InteractionWiredChestCurrency chest;

    @BeforeEach
    void setUp() {
        this.previousStore = ChestStores.use(this.store);
        String settings = new ChestStorage().toSettingsJson();
        this.store.chests.put(CHEST, new ChestStore.ChestRow(CHEST, ChestStorage.KIND_CURRENCY, 500, 3, settings));
        this.chest = new InteractionWiredChestCurrency(CHEST, OWNER, mock(Item.class), "", 0, 0);
    }

    @AfterEach
    void tearDown() {
        ChestStores.use(this.previousStore);
    }

    @Test
    void anUnreadChestIsNotSavedOverItsRow() {
        ChestStore.ChestRow before = this.store.chests.get(CHEST);
        this.store.chestFails = true;

        assertEquals(0, this.chest.getContents().total(ChestStorage.KIND_CURRENCY));
        assertFalse(this.chest.isRead());
        this.store.chestFails = false;
        this.chest.persistContents();

        assertEquals(before, this.store.chests.get(CHEST));
    }

    @Test
    void itIsReadAgainAfterTheWait() throws Exception {
        this.store.chestFails = true;
        this.chest.getContents();
        this.chest.getContents();
        assertEquals(1, this.store.reads, "a store that is down is not asked on every use");

        this.store.chestFails = false;
        ReadRetries.elapse(InteractionWiredChest.class, this.chest);

        assertEquals(500, this.chest.getContents().total(ChestStorage.KIND_CURRENCY));
        assertEquals(3, this.chest.getContents().getCapacityLevel());
        assertTrue(this.chest.isRead());
    }

    @Test
    void furniThatCannotBeReadLeaveTheWholeChestUnread() {
        this.store.itemsFail = true;

        assertEquals(0, this.chest.getContents().getCapacityLevel());
        assertFalse(this.chest.isRead());
    }

    @Test
    void anUpgradeOfAnUnreadChestIsNotPaidFor() throws Exception {
        this.store.chestFails = true;
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        Room room = mock(Room.class);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(OWNER);
        when(info.getCurrentRoom()).thenReturn(room);
        when(info.getCredits()).thenReturn(1_000_000);
        when(info.getCurrencyAmount(anyInt())).thenReturn(1_000_000);
        when(room.getUserItem(CHEST)).thenReturn(this.chest);
        GameClient client = mock(GameClient.class);
        when(client.getUser()).thenReturn(user);
        ChestUpgradeCapacityEvent event = new ChestUpgradeCapacityEvent();
        event.client = client;
        event.packet = new ClientMessage(0, Unpooled.buffer().writeInt(CHEST).writeInt(1));

        event.handle();

        verify(user, never()).giveCredits(anyInt());
        verify(user, never()).givePoints(anyInt(), anyInt());
        verify(client).sendResponse(any(MessageComposer.class));
        assertEquals(3, this.store.chests.get(CHEST).capacityLevel());
    }

    private static final class FailingStore extends InMemoryChestStore {
        private boolean chestFails;
        private boolean itemsFail;
        private int reads;

        @Override
        public synchronized ChestRow loadChest(int chestId) {
            this.reads++;
            if (this.chestFails) throw new ChestUnreadableException(chestId, new SQLException("down"));
            return super.loadChest(chestId);
        }

        @Override
        public synchronized List<StoredRow> loadItems(int chestId) {
            if (this.itemsFail) throw new ChestUnreadableException(chestId, new SQLException("down"));
            return super.loadItems(chestId);
        }
    }
}
