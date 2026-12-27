package polaris.messages.incoming.camera;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Answers;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.TextsManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.camera.CameraPublishWaitMessageComposer;
import polaris.plugin.PluginManager;

/** The checkout is always answered, and "published" only once the photo is stored. */
class CameraPublishToWebEventTest {
    private static final int TAKEN = 1_700_000_000;
    private static final int NOW = TAKEN + 10;
    private static final String URL = "http://localhost/camera/1_" + TAKEN + ".png";

    private final GameClient client = mock(GameClient.class);
    private final User user = mock(User.class);
    private final UserInfo info = mock(UserInfo.class);
    private final Room room = mock(Room.class);
    private final PreparedStatement statement = mock(PreparedStatement.class);
    private final List<CameraPublishWaitMessageComposer> answers = new ArrayList<>();

    private MockedStatic<Emulator> emulator;

    @BeforeEach
    void setUp() throws Exception {
        when(client.getUser()).thenReturn(user);
        org.mockito.Mockito.doAnswer(call -> {
                    if (call.getArgument(0) instanceof CameraPublishWaitMessageComposer answer) answers.add(answer);
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));
        when(user.getUserInfo()).thenReturn(info);
        when(user.tryTakePoints(anyInt(), anyInt())).thenReturn(true);
        when(info.getCurrencyAmount(anyInt())).thenReturn(1000);
        when(info.getPhotoTimestamp()).thenReturn(TAKEN);
        when(info.getPhotoJSON()).thenReturn("{\"t\":" + TAKEN + "}");
        when(info.getPhotoURL()).thenReturn(URL);
        when(info.getPhotoRoomId()).thenReturn(7);
        when(info.getCurrentRoom()).thenReturn(room);
        when(room.getId()).thenReturn(7);

        GameEnvironment environment = mock(GameEnvironment.class, Answers.RETURNS_DEEP_STUBS);
        when(environment.getRoomManager().loadRoom(anyInt())).thenReturn(room);
        TextsManager texts = mock(TextsManager.class);
        when(texts.getValue(anyString(), anyString())).thenAnswer(call -> call.getArgument(1));
        PluginManager plugins = mock(PluginManager.class);
        when(plugins.fireEvent(any())).thenAnswer(call -> call.getArgument(0));
        polaris.database.Database database = mock(polaris.database.Database.class, Answers.RETURNS_DEEP_STUBS);
        Connection connection = mock(Connection.class);
        DataSource source = database.getDataSource();
        when(source.getConnection()).thenReturn(connection);
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getTexts).thenReturn(texts);
        emulator.when(Emulator::getPluginManager).thenReturn(plugins);
        emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
        emulator.when(Emulator::getDatabase).thenReturn(database);
        emulator.when(Emulator::getIntUnixTimestamp).thenReturn(NOW);
    }

    @AfterEach
    void tearDown() {
        emulator.close();
    }

    @Test
    void aPublishedPhotoIsAnsweredWithItsAddress() throws Exception {
        this.publish();

        verify(this.statement).execute();
        this.assertAnswer(true, 0, URL);
    }

    @Test
    void aFailedInsertIsNotPublished() throws Exception {
        when(this.statement.execute()).thenThrow(new SQLException("expected"));
        this.publish();

        this.assertAnswer(false, 0, "");
        verify(this.user)
                .givePoints(
                        CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE,
                        CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS,
                        "camera.publish.refund");
    }

    @Test
    void everyRefusalIsAnswered() throws Exception {
        when(this.room.getId()).thenReturn(8);
        this.publish();
        this.assertAnswer(false, 0, "");
        when(this.room.getId()).thenReturn(7);

        this.answers.clear();
        when(this.info.getCurrencyAmount(anyInt())).thenReturn(-1);
        this.publish();
        this.assertAnswer(false, 0, "");
        when(this.info.getCurrencyAmount(anyInt())).thenReturn(1000);

        this.answers.clear();
        when(this.info.getPhotoTimestamp()).thenReturn(0);
        this.publish();
        this.assertAnswer(false, 0, "");

        verify(this.statement, never()).execute();
        verify(this.user, never()).tryTakePoints(anyInt(), anyInt());
    }

    @Test
    void aPhotoTooSoonGetsTheSecondsToWait() {
        when(this.info.getWebPublishTimestamp()).thenReturn(NOW - 1);
        this.publish();

        this.assertAnswer(false, CameraPublishToWebEvent.CAMERA_PUBLISH_DELAY - 1, URL);
    }

    private void publish() {
        CameraPublishToWebEvent event = new CameraPublishToWebEvent();
        event.client = this.client;
        event.handle();
    }

    private void assertAnswer(boolean published, int seconds, String data) {
        assertEquals(1, this.answers.size());
        CameraPublishWaitMessageComposer answer = this.answers.getFirst();
        io.netty.buffer.ByteBuf bytes = answer.compose().get();
        bytes.skipBytes(6);
        assertEquals(published, bytes.readBoolean());
        assertEquals(seconds, bytes.readInt());
        if (bytes.isReadable()) {
            assertEquals(
                    data,
                    bytes.readCharSequence(bytes.readUnsignedShort(), java.nio.charset.StandardCharsets.UTF_8)
                            .toString());
        } else {
            assertEquals("", data);
        }
    }
}
