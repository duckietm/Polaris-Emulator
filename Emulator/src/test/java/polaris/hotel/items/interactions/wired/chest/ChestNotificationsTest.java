package polaris.hotel.items.interactions.wired.chest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.ChestNotificationInbox;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.items.ChestNotificationComposer;

/** When the owner of a chest hears what happened to it: at once, at the next login, or not at all. */
class ChestNotificationsTest {
    private static final int OWNER = 2;

    private final Room room = mock(Room.class);
    private final GameClient client = mock(GameClient.class);
    private final User owner = mock(User.class);

    ChestNotificationsTest() {
        when(this.room.getId()).thenReturn(33);
        when(this.owner.getClient()).thenReturn(this.client);
    }

    private InteractionWiredChest chest(int mode, User online) {
        InteractionWiredChestCurrency chest =
                spy(new InteractionWiredChestCurrency(60, OWNER, mock(Item.class), "", 0, 0));
        chest.getContents().setNotifications(true, true, true, true, true, mode);
        doReturn(online).when(chest).owner();
        return chest;
    }

    @Test
    void theOwnerIsNotToldAboutTheirOwnWithdrawal() {
        polaris.hotel.users.UserInfo ownInfo = mock(polaris.hotel.users.UserInfo.class);
        when(ownInfo.getId()).thenReturn(OWNER);
        when(this.owner.getUserInfo()).thenReturn(ownInfo);
        ChestNotifications.withdrawal(this.chest(0, this.owner), this.room, this.owner, 5);
        verify(this.client, never()).sendResponse(isA(ChestNotificationComposer.class));

        polaris.hotel.users.UserInfo visitorInfo = mock(polaris.hotel.users.UserInfo.class);
        when(visitorInfo.getId()).thenReturn(9);
        when(visitorInfo.getUsername()).thenReturn("Visitor");
        User visitor = mock(User.class);
        when(visitor.getUserInfo()).thenReturn(visitorInfo);
        ChestNotifications.withdrawal(this.chest(0, this.owner), this.room, visitor, 5);
        verify(this.client, times(1)).sendResponse(isA(ChestNotificationComposer.class));
    }

    @Test
    void theSecondModeStaysQuietWhileTheOwnerIsInTheRoom() {
        when(this.room.getUser(OWNER)).thenReturn(this.owner);
        ChestNotifications.wired(this.chest(1, this.owner), this.room, 5);
        verify(this.client, never()).sendResponse(isA(ChestNotificationComposer.class));

        ChestNotifications.wired(this.chest(0, this.owner), this.room, 5);
        verify(this.client, times(1)).sendResponse(isA(ChestNotificationComposer.class));

        when(this.room.getUser(OWNER)).thenReturn(null);
        ChestNotifications.wired(this.chest(1, this.owner), this.room, 5);
        verify(this.client, times(2)).sendResponse(isA(ChestNotificationComposer.class));

        ChestNotifications.wired(this.chest(2, this.owner), this.room, 5);
        verify(this.client, times(2)).sendResponse(isA(ChestNotificationComposer.class));
    }

    @Test
    void anOwnerWhoIsAwayHearsItLaterUnlessTheyNeverWantTo() {
        try (MockedStatic<ChestNotificationInbox> inbox = mockStatic(ChestNotificationInbox.class)) {
            ChestNotifications.wired(this.chest(2, null), this.room, 5);
            inbox.verify(() -> ChestNotificationInbox.store(anyInt(), any()), never());

            ChestNotifications.wired(this.chest(1, null), this.room, 5);
            inbox.verify(() -> ChestNotificationInbox.store(
                    OWNER,
                    new ChestNotificationInbox.Entry(60, 33, ChestNotificationComposer.REASON_WIRED, "", "", 5)));
        }
    }

    @Test
    void theRoomComesLastAndIsZeroWhenUnknown() {
        assertEquals(33, lastInt(new ChestNotificationComposer(60, 1, "a", "b", 5, 33)));
        assertEquals(0, lastInt(new ChestNotificationComposer(60, 1, "a", "b", 5)));
    }

    private static int lastInt(ChestNotificationComposer composer) {
        ByteBuf wire = composer.compose().get();
        try {
            return wire.getInt(wire.writerIndex() - 4);
        } finally {
            wire.release();
        }
    }
}
