package polaris.messages.incoming.camera;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.TextsManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.camera.CameraRoomThumbnailSavedComposer;

/** A refusal used to leave the thumbnail camera locked until the client gave up waiting. */
class CameraRoomThumbnailEventTest {
    private static final int NOW = 1_700_000_000;

    private final GameClient client = mock(GameClient.class);
    private final User user = mock(User.class);
    private final UserInfo info = mock(UserInfo.class);
    private final Room room = mock(Room.class);
    private MockedStatic<Emulator> emulator;

    @BeforeEach
    void setUp() {
        CameraQuota.reset();
        when(client.getUser()).thenReturn(user);
        when(user.getUserInfo()).thenReturn(info);
        when(user.hasPermission("acc_camera")).thenReturn(true);
        when(info.getId()).thenReturn(1);
        when(info.getCurrentRoom()).thenReturn(room);
        TextsManager texts = mock(TextsManager.class);
        when(texts.getValue(anyString())).thenAnswer(call -> call.getArgument(0));
        emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getTexts).thenReturn(texts);
        emulator.when(Emulator::getIntUnixTimestamp).thenReturn(NOW);
    }

    @AfterEach
    void tearDown() {
        emulator.close();
        CameraQuota.reset();
    }

    @Test
    void everyRefusalUnlocksTheCamera() {
        this.send();
        verify(this.client).sendResponse(isA(CameraRoomThumbnailSavedComposer.class));
        verify(this.user, never()).alert(anyString());

        when(this.room.isOwner(this.user)).thenReturn(true);
        CameraQuota.markThumbnail(1, NOW);
        this.send();
        when(this.user.hasPermission("acc_camera")).thenReturn(false);
        this.send();

        verify(this.client, times(3)).sendResponse(isA(CameraRoomThumbnailSavedComposer.class));
        verify(this.user).alert("camera.wait");
        verify(this.user).alert("camera.permission");
    }

    @Test
    void theAnswerSaysWhetherItWasSaved() {
        ByteBuf saved = new CameraRoomThumbnailSavedComposer().compose().get();
        saved.skipBytes(6);
        assertTrue(saved.readBoolean());
        assertFalse(saved.readBoolean());

        ByteBuf refused =
                new CameraRoomThumbnailSavedComposer(false, true).compose().get();
        refused.skipBytes(6);
        assertFalse(refused.readBoolean());
        assertTrue(refused.readBoolean());
    }

    private void send() {
        CameraRoomThumbnailEvent event = new CameraRoomThumbnailEvent();
        event.client = this.client;
        event.handle();
    }
}
