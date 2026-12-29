package polaris.hotel.rooms;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.wired.WiredRoomSettingsDataComposer;

/** A changed group rank or right tells the user at once what they may do with the room's wired. */
class RoomWiredAccessPublishTest {
    private final Room room = mock(Room.class);
    private final User user = mock(User.class);
    private final GameClient client = mock(GameClient.class);
    private final ConcurrentHashMap<Integer, User> users = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(7);
        when(this.user.getUserInfo()).thenReturn(info);
        when(this.user.getClient()).thenReturn(this.client);
        when(this.room.getCurrentUsers()).thenReturn(this.users);
        RoomWiredAccessService service = new RoomWiredAccessService(this.room, mock(RoomRepository.class));
        when(this.room.wiredAccess()).thenReturn(service);
    }

    @Test
    void aUserInTheRoomGetsTheWiredSettings() {
        this.users.put(7, this.user);
        RoomWiredAccessService.publish(this.room, this.user);
        verify(this.client).sendResponse(any(WiredRoomSettingsDataComposer.class));
    }

    @Test
    void aUserStillEnteringGetsNothing() {
        RoomWiredAccessService.publish(this.room, this.user);
        verify(this.client, never()).sendResponse(any(WiredRoomSettingsDataComposer.class));
    }
}
