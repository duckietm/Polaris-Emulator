package polaris.hotel.items.interactions.mysterybox;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.catalog.CatalogItem;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.threading.ThreadPooling;

/** Two players answer each other: who opened the wait cannot end it, and nothing is used up without a prize. */
class MysteryBoxAnswerTest {
    private static final int BOX = 9001;

    private final MysteryBoxManager manager = MysteryBoxManager.getInstance();
    private final MysteryBoxPrizes prizes = mock(MysteryBoxPrizes.class);
    private final Room room = mock(Room.class);
    private final UserItem box = this.item(mock(UserItem.class), BOX, 1, "mystery_box_red");
    private final UserItem key = this.item(mock(InteractionMysteryBoxKey.class), 9002, 2, "mystery_key_red");
    private final User boxOwner = this.user(1);
    private final User keyOwner = this.user(2);
    private MockedStatic<MysteryBoxPrizes> pool;
    private MockedStatic<Emulator> emulator;

    private UserItem item(UserItem item, int id, int owner, String name) {
        Item base = mock(Item.class);
        when(base.getName()).thenReturn(name);
        when(item.getId()).thenReturn(id);
        when(item.getUserId()).thenReturn(owner);
        when(item.getBaseItem()).thenReturn(base);
        when(this.room.getUserItem(id)).thenReturn(item);
        return item;
    }

    private User user(int id) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        when(this.room.getUser(id)).thenReturn(user);
        return user;
    }

    @BeforeEach
    void setUp() {
        this.emulator = mockStatic(Emulator.class);
        this.emulator.when(Emulator::getThreading).thenReturn(mock(ThreadPooling.class));
        this.emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1000);
        this.pool = mockStatic(MysteryBoxPrizes.class);
        this.pool.when(MysteryBoxPrizes::getInstance).thenReturn(this.prizes);
        when(this.room.getFloorItems()).thenReturn(Set.of(this.box, this.key));
        when(this.room.claimItem(any())).thenReturn(true);
        when(this.prizes.give(any(), any())).thenReturn(new MysteryBoxPrizes.Won("i", 7));
    }

    @AfterEach
    void tearDown() {
        this.manager.cancel(this.boxOwner);
        this.pool.close();
        this.emulator.close();
    }

    @Test
    void theKeyOwnerMayOpenTheWaitAndOnlyTheBoxOwnerEndsIt() {
        CatalogItem prize = mock(CatalogItem.class);
        when(this.prizes.drawCatalogItem(anyString())).thenReturn(prize);

        this.manager.clickBox(this.keyOwner, this.room, this.box);
        this.manager.clickKey(this.keyOwner, this.room, this.key);
        assertNotNull(this.manager.waitOn(BOX));
        verify(this.room, never()).claimItem(any());

        this.manager.clickBox(this.boxOwner, this.room, this.box);
        assertNull(this.manager.waitOn(BOX));
        verify(this.prizes).give(this.boxOwner, prize);
        verify(this.prizes).give(this.keyOwner, prize);
        verify(this.room).removeUserItem(this.box);
        verify(this.room).removeUserItem(this.key);
    }

    @Test
    void withoutPrizesBoxAndKeyStay() {
        this.manager.clickBox(this.boxOwner, this.room, this.box);
        this.manager.clickKey(this.keyOwner, this.room, this.key);

        assertNull(this.manager.waitOn(BOX));
        verify(this.room, never()).claimItem(any());
        verify(this.room, never()).removeUserItem(any());
    }

    @Test
    void aBoxWithoutAKeyInTheRoomSaysSo() {
        when(this.room.getFloorItems()).thenReturn(Set.of(this.box));

        this.manager.clickBox(this.boxOwner, this.room, this.box);

        assertNull(this.manager.waitOn(BOX));
        verify(this.boxOwner)
                .whisperLocalizedOrDefault(
                        org.mockito.ArgumentMatchers.eq("furniture.mysterybox.no_key"), anyString(), any());
        assertEquals(0, this.manager.waitFor(9002) == null ? 0 : 1);
    }
}
