package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.hotel.catalog.layouts.RoomBundleLayout;
import polaris.hotel.permissions.RankLimits;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.ForwardToRoomComposer;

/** The new-user room gift ({@code nux_gifts.type = room}) copies the room its value names. */
class NewUserGiftRoomTest {
    private MockedStatic<RoomBundleLayout> layout;
    private MockedStatic<RankLimits> limits;
    private RoomManager rooms;
    private User user;
    private Room source;

    @BeforeEach
    void setUp() {
        this.layout = mockStatic(RoomBundleLayout.class);
        this.limits = mockStatic(RankLimits.class);
        this.limits.when(() -> RankLimits.rooms(any(User.class))).thenReturn(25);
        this.rooms = mock(RoomManager.class);
        this.user = mock(User.class, RETURNS_DEEP_STUBS);
        when(this.user.getUserInfo().getId()).thenReturn(7);
        when(this.user.getUserInfo().getUsername()).thenReturn("Newbie");
        this.source = mock(Room.class);
        when(this.rooms.loadRoom(12)).thenReturn(this.source);
    }

    @AfterEach
    void tearDown() {
        this.layout.close();
        this.limits.close();
    }

    private static NewUserGift roomGift(String value) {
        return new NewUserGift(1, NewUserGift.Type.ROOM, "room.png", Map.of("", value));
    }

    @Test
    void theRoomIsCopiedAndTheUserSentIn() {
        Room copy = mock(Room.class);
        this.layout
                .when(() -> RoomBundleLayout.copyRoomTo(this.source, 7, "Newbie"))
                .thenReturn(40);
        when(this.rooms.loadRoom(40)).thenReturn(copy);

        roomGift(" 12 ").giveRoom(this.user, this.rooms);

        this.layout.verify(() -> RoomBundleLayout.copyLookTo(this.source, copy));
        verify(this.user.getClient()).sendResponse(any(ForwardToRoomComposer.class));
    }

    @Test
    void nothingIsCopiedOverTheRoomLimit() {
        when(this.rooms.countRoomsForUser(this.user)).thenReturn(25);

        roomGift("12").giveRoom(this.user, this.rooms);

        this.layout.verify(() -> RoomBundleLayout.copyRoomTo(any(), anyInt(), anyString()), never());
    }

    @Test
    void aGiftWithoutAnExistingRoomCopiesNothing() {
        roomGift("not a room").giveRoom(this.user, this.rooms);
        roomGift("99").giveRoom(this.user, this.rooms);

        this.layout.verify(() -> RoomBundleLayout.copyRoomTo(any(), anyInt(), anyString()), never());
        assertEquals(0, roomGift("x").roomToCopy());
        assertEquals(12, roomGift("12").roomToCopy());
    }
}
