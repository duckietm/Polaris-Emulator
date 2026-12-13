package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.messenger.Messenger;
import polaris.hotel.messenger.MessengerBuddy;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.hotelview.HotelViewComposer;
import polaris.messages.outgoing.rooms.RoomEnterErrorComposer;

/** Door mode 7, "friends only": the owner's friends walk in, anyone else is told so and sent back. */
class RoomFriendsOnlyDoorTest {
    private static final int OWNER = 7;
    private static final int VISITOR = 9;

    private final Room room = mock(Room.class);
    private final List<String> opened = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(this.room.getOwnerId()).thenReturn(OWNER);
        when(this.room.getId()).thenReturn(41);
        when(this.room.getState()).thenReturn(RoomState.FRIENDS_ONLY);
    }

    private static User user(int id, boolean friendOfOwner) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(id);
        when(info.getRoomQueueId()).thenReturn(41);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(mock(GameClient.class));
        Messenger messenger = mock(Messenger.class);
        when(messenger.getFriend(OWNER)).thenReturn(friendOfOwner ? mock(MessengerBuddy.class) : null);
        when(user.getMessenger()).thenReturn(messenger);
        return user;
    }

    private void enter(User user) {
        new RoomEntryService(
                        id -> this.room,
                        ignored -> {},
                        ignored -> this.opened.add("content"),
                        ignored -> this.room,
                        (u, ignored) -> true,
                        (u, target, door, reconnect) -> this.opened.add("open"))
                .enter(user, 41, "", false, null, false);
    }

    @Test
    void theDoorModeIsSevenAsOnTheWire() {
        assertEquals(7, RoomState.FRIENDS_ONLY.getState());
        assertEquals(RoomState.FRIENDS_ONLY, RoomState.fromState(7));
        assertEquals(RoomState.INVISIBLE, RoomState.fromState(3));
        assertNull(RoomState.fromState(4));
    }

    @Test
    void aFriendOfTheOwnerEnters() {
        enter(user(VISITOR, true));
        assertEquals(List.of("content", "open"), this.opened);
    }

    @Test
    void theOwnerRightsHoldersAndStaffEnterWithoutBeingFriends() {
        when(this.room.isOwner(org.mockito.ArgumentMatchers.argThat(
                        u -> u != null && u.getUserInfo().getId() == OWNER)))
                .thenReturn(true);
        enter(user(OWNER, false));

        User withRights = user(VISITOR, false);
        when(this.room.hasRights(withRights)).thenReturn(true);
        enter(withRights);

        User staff = user(VISITOR, false);
        when(staff.hasPermission(Permission.ACC_ENTERANYROOM)).thenReturn(true);
        enter(staff);

        assertEquals(List.of("content", "open", "content", "open", "content", "open"), this.opened);
    }

    @Test
    void aStrangerIsToldTheRoomIsForFriendsAndSentBack() {
        User stranger = user(VISITOR, false);
        enter(stranger);

        assertEquals(List.of(), this.opened);
        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(stranger.getClient(), org.mockito.Mockito.times(2)).sendResponse(sent.capture());
        RoomEnterErrorComposer error =
                (RoomEnterErrorComposer) sent.getAllValues().getFirst();
        assertEquals(RoomEnterErrorComposer.ROOM_ERROR_CANT_ENTER, error.getErrorCode());
        assertEquals("friends_only", error.getQueError());
        assertTrue(sent.getAllValues().get(1) instanceof HotelViewComposer);
    }

    @Test
    void aUserWithoutAMessengerIsNoFriend() {
        User loading = user(VISITOR, false);
        when(loading.getMessenger()).thenReturn(null);
        enter(loading);
        assertEquals(List.of(), this.opened);
    }
}
