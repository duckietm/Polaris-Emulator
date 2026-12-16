package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.generic.alerts.GenericErrorMessagesComposer;
import polaris.messages.outgoing.hotelview.HotelViewComposer;
import polaris.messages.outgoing.rooms.RoomEnterErrorComposer;
import polaris.plugin.PluginManager;

class RoomEntryPolicyBehaviorTest {

    private PluginManager originalPlugins;

    @BeforeEach
    void installPlugins() throws Exception {
        Field field = Emulator.class.getDeclaredField("pluginManager");
        field.setAccessible(true);
        this.originalPlugins = (PluginManager) field.get(null);
        PluginManager plugins = mock(PluginManager.class);
        doAnswer(invocation -> invocation.getArgument(0)).when(plugins).fireEvent(any());
        field.set(null, plugins);
    }

    @AfterEach
    void restorePlugins() throws Exception {
        Field field = Emulator.class.getDeclaredField("pluginManager");
        field.setAccessible(true);
        field.set(null, this.originalPlugins);
    }

    @Test
    void bannedUserIsRejectedBeforeRoomOpening() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room room = room(41, RoomState.OPEN);
        User user = user(41);
        when(room.isBanned(user)).thenReturn(true);
        manager.registerActiveRoom(room);

        manager.enterRoom(user, 41, "");

        verify(user.getClient()).sendResponse(any(RoomEnterErrorComposer.class));
        assertSame(null, manager.openedRoom);
    }

    @Test
    void wrongPasswordReturnsTheEstablishedErrorAndHotelView() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room room = room(41, RoomState.PASSWORD);
        User user = user(41);
        when(room.getPassword()).thenReturn("secret");
        manager.registerActiveRoom(room);

        manager.enterRoom(user, 41, "wrong");

        verify(user.getClient()).sendResponse(any(GenericErrorMessagesComposer.class));
        verify(user.getClient()).sendResponse(any(HotelViewComposer.class));
        assertSame(null, manager.openedRoom);
    }

    @Test
    void refusedEntryLoadsOnlyTheAccessDataNotTheRoomContents() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room room = room(41, RoomState.PASSWORD);
        User user = user(41);
        when(room.getPassword()).thenReturn("secret");
        when(room.isPreLoaded()).thenReturn(true);
        manager.registerActiveRoom(room);

        manager.enterRoom(user, 41, "wrong");

        verify(room).loadAccessData();
        verify(room, never()).loadData();
        verify(room, never()).waitForLoad();
        verify(room, never()).startBackgroundLoad();
        assertSame(null, manager.openedRoom);
    }

    @Test
    void grantedEntryLoadsTheRoomContentsBeforeOpening() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room room = room(41, RoomState.PASSWORD);
        User user = user(41);
        when(room.getPassword()).thenReturn("secret");
        when(room.isPreLoaded()).thenReturn(true);
        manager.registerActiveRoom(room);

        manager.enterRoom(user, 41, "secret");

        InOrder order = inOrder(room);
        order.verify(room).loadAccessData();
        order.verify(room).loadData();
        assertSame(room, manager.openedRoom);
    }

    @Test
    void openRoomPolicyPreservesTheRequestedSpawnInputs() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room room = room(41, RoomState.OPEN);
        User user = user(41);
        RoomTile door = mock(RoomTile.class);
        manager.registerActiveRoom(room);

        manager.enterRoom(user, 41, "", false, door, true);

        assertSame(room, manager.openedRoom);
        assertSame(door, manager.openedDoor);
    }

    @Test
    void enteringAnotherRoomTakesTheUserOutOfTheDoorbellLineTheyWereIn() {
        RecordingRoomManager manager = new RecordingRoomManager();
        Room rang = room(30, RoomState.LOCKED);
        Room target = room(41, RoomState.OPEN);
        User user = user(30);
        manager.registerActiveRoom(rang);
        manager.registerActiveRoom(target);

        manager.enterRoom(user, 41, "");

        verify(rang).removeFromQueue(user);
        verify(target, never()).removeFromQueue(user);
        verify(user.getUserInfo()).setRoomQueueId(0);
        assertSame(target, manager.openedRoom);
    }

    private static Room room(int id, RoomState state) {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(id);
        when(room.getState()).thenReturn(state);
        return room;
    }

    private static User user(int queuedRoomId) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        GameClient client = mock(GameClient.class);
        when(info.getRoomQueueId()).thenReturn(queuedRoomId);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getClient()).thenReturn(client);
        return user;
    }

    private static final class RecordingRoomManager extends RoomManager {
        private Room openedRoom;
        private RoomTile openedDoor;

        private RecordingRoomManager() {
            super(false);
        }

        @Override
        void openRoom(User user, Room room, RoomTile doorLocation, boolean isReconnectSpawn) {
            this.openedRoom = room;
            this.openedDoor = doorLocation;
        }
    }
}
