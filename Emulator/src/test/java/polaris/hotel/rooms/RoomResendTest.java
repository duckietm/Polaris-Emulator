package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.channel.Channel;
import java.lang.reflect.Field;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.CryptoConfig;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.incoming.rooms.RequestRoomHeightmapEvent;

/** A client that reconnected and kept its room open asks once for what it missed. */
class RoomResendTest {
    private final RoomManager rooms = mock(RoomManager.class);
    private final GameClient client = mock(GameClient.class);
    private final User user = mock(User.class);
    private final UserInfo info = mock(UserInfo.class);
    private final Room room = mock(Room.class);
    private Field environmentField;
    private Object original;

    @BeforeEach
    void setUp() throws Exception {
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getRoomManager()).thenReturn(this.rooms);
        this.environmentField = Emulator.class.getDeclaredField("gameEnvironment");
        this.environmentField.setAccessible(true);
        this.original = this.environmentField.get(null);
        this.environmentField.set(null, environment);
        when(this.client.getUser()).thenReturn(this.user);
        when(this.user.getClient()).thenReturn(this.client);
        when(this.user.getUserInfo()).thenReturn(this.info);
    }

    @AfterEach
    void tearDown() throws Exception {
        this.environmentField.set(null, this.original);
    }

    private void ask() throws Exception {
        RequestRoomHeightmapEvent event = new RequestRoomHeightmapEvent();
        event.client = this.client;
        event.handle();
    }

    @Test
    void aPlayerStillInTheRoomGetsItAgainWithoutEntering() throws Exception {
        when(this.info.getCurrentRoom()).thenReturn(this.room);
        when(this.client.takeRoomCatchUp()).thenReturn(true, false);

        this.ask();
        this.ask();

        verify(this.rooms).resendRoom(this.user, this.room);
        verify(this.rooms, never()).enterRoom(any(User.class), any(Room.class));
    }

    @Test
    void aPlayerInNoRoomGetsNothingAndKeepsTheRequest() throws Exception {
        this.ask();

        verify(this.client, never()).takeRoomCatchUp();
        verify(this.rooms, never()).resendRoom(any(), any());
    }

    @Test
    void aPlayerEnteringARoomIsLetInAsBefore() throws Exception {
        when(this.info.getLoadingRoom()).thenReturn(41);
        when(this.rooms.loadRoom(41)).thenReturn(this.room);
        when(this.room.getLayout()).thenReturn(mock(RoomLayout.class));

        this.ask();

        verify(this.rooms).enterRoom(this.user, this.room);
        verify(this.rooms, never()).resendRoom(any(), any());
    }

    @Test
    void oneConnectionCatchesUpOnce() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getCrypto).thenReturn(mock(CryptoConfig.class));
            GameClient connection = new GameClient(mock(Channel.class));

            assertTrue(connection.takeRoomCatchUp());
            assertFalse(connection.takeRoomCatchUp());
        }
    }
}
