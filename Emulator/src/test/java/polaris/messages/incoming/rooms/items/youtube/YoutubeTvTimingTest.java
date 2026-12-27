package polaris.messages.incoming.rooms.items.youtube;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.ItemManager;
import polaris.hotel.items.YoutubeManager;
import polaris.hotel.items.interactions.InteractionYoutubeTV;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeVideoComposer;
import polaris.threading.ThreadPooling;

/**
 * The YouTube TV's clock: a double pause or resume, a playlist change and a viewer opening the TV mid-video.
 */
class YoutubeTvTimingTest {
    private static final int TV_ID = 55;

    private final List<Field> fields = new ArrayList<>();
    private final List<Object> originals = new ArrayList<>();
    private GameClient client;
    private Room room;
    private InteractionYoutubeTV tv;
    private YoutubeManager.YoutubePlaylist playlist;
    private ThreadPooling threading;

    @BeforeEach
    void setUp() throws Exception {
        this.client = mock(GameClient.class);
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        this.room = mock(Room.class);
        when(this.client.getUser()).thenReturn(user);
        when(user.getUserInfo()).thenReturn(info);
        when(info.getCurrentRoom()).thenReturn(this.room);
        when(this.room.isOwner(user)).thenReturn(true);

        this.tv = mock(InteractionYoutubeTV.class);
        when(this.tv.getId()).thenReturn(TV_ID);
        Item base = mock(Item.class);
        when(base.getId()).thenReturn(9);
        when(this.tv.getBaseItem()).thenReturn(base);
        when(this.room.getUserItem(TV_ID)).thenReturn(this.tv);

        YoutubeManager.YoutubeVideo video = mock(YoutubeManager.YoutubeVideo.class);
        when(video.getDuration()).thenReturn(300);
        this.playlist = mock(YoutubeManager.YoutubePlaylist.class);
        when(this.playlist.getId()).thenReturn("PL1");
        when(this.playlist.getVideos()).thenReturn(new ArrayList<>(List.of(video)));
        this.tv.currentPlaylist = this.playlist;
        this.tv.currentVideo = video;

        YoutubeManager youtube = mock(YoutubeManager.class);
        when(youtube.getPlaylistsFor(9, TV_ID)).thenReturn(new ArrayList<>(List.of(this.playlist)));
        ItemManager items = mock(ItemManager.class);
        when(items.getYoutubeManager()).thenReturn(youtube);
        GameEnvironment environment = mock(GameEnvironment.class);
        when(environment.getItemManager()).thenReturn(items);
        this.threading = mock(ThreadPooling.class);

        this.swap("gameEnvironment", environment);
        this.swap("threading", this.threading);
    }

    private void swap(String name, Object value) throws Exception {
        Field field = Emulator.class.getDeclaredField(name);
        field.setAccessible(true);
        this.fields.add(field);
        this.originals.add(field.get(null));
        field.set(null, value);
    }

    @AfterEach
    void restore() throws Exception {
        for (int i = 0; i < this.fields.size(); i++) this.fields.get(i).set(null, this.originals.get(i));
    }

    private static ClientMessage packet(Object... values) {
        ByteBuf buffer = Unpooled.buffer();
        for (Object value : values) {
            if (value instanceof Integer number) buffer.writeInt(number);
            else {
                byte[] bytes = ((String) value).getBytes(StandardCharsets.UTF_8);
                buffer.writeShort(bytes.length);
                buffer.writeBytes(bytes);
            }
        }
        return new ClientMessage(0, buffer);
    }

    private void stateChange(int state) throws Exception {
        YoutubeRequestStateChange handler = new YoutubeRequestStateChange();
        handler.client = this.client;
        handler.packet = packet(TV_ID, state);
        handler.handle();
    }

    @Test
    void aSecondPauseDoesNotCountThePlayedTimeAgain() throws Exception {
        this.tv.playing = true;
        this.tv.startedWatchingAt = Emulator.getIntUnixTimestamp() - 40;
        this.tv.offset = 10;

        this.stateChange(2);
        int afterFirst = this.tv.offset;
        this.stateChange(2);

        assertTrue(afterFirst >= 50, "the first pause counts the 40 seconds played: " + afterFirst);
        assertEquals(afterFirst, this.tv.offset, "a second pause adds nothing");
        verify(this.room).sendComposer(any(ServerMessage.class));
    }

    @Test
    void aResumeWhilePlayingKeepsTheClock() throws Exception {
        this.tv.playing = true;
        this.tv.startedWatchingAt = 1234;
        this.tv.offset = 10;

        this.stateChange(3);

        assertEquals(1234, this.tv.startedWatchingAt);
        assertEquals(10, this.tv.offset);
        verify(this.threading, never()).run(any(Runnable.class), anyLong());
    }

    @Test
    void aNewPlaylistStartsPlayingFromTheBeginning() throws Exception {
        this.tv.playing = false;
        this.tv.startedWatchingAt = 0;
        this.tv.offset = 120;

        YoutubeRequestPlaylistChange handler = new YoutubeRequestPlaylistChange();
        handler.client = this.client;
        handler.packet = packet(TV_ID, "PL1");
        handler.handle();

        assertTrue(this.tv.playing);
        assertEquals(0, this.tv.offset);
        assertEquals(polaris.WiredPlatform.unixTimestamp(), this.tv.startedWatchingAt);
    }

    @Test
    void openingTheTvSendsTheVideoAfterTheList() throws Exception {
        this.tv.playing = false;
        this.tv.startedWatchingAt = 0;
        this.tv.offset = 30;

        YoutubeRequestPlaylists handler = new YoutubeRequestPlaylists();
        handler.client = this.client;
        handler.packet = packet(TV_ID);
        handler.handle();

        ArgumentCaptor<MessageComposer> sent = ArgumentCaptor.forClass(MessageComposer.class);
        verify(this.client, org.mockito.Mockito.times(2)).sendResponse(sent.capture());
        assertInstanceOf(YoutubeVideoComposer.class, sent.getAllValues().get(1), "the list clears the player");
    }

    @Test
    void theOwnerOfTheTvControlsItInAnotherRoomAndAVisitorDoesNot() {
        User visitor = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(visitor.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(8);
        when(this.tv.getUserId()).thenReturn(9);
        assertFalse(YoutubeRequestPlaylistChange.mayControl(this.room, this.tv, visitor));

        when(this.tv.getUserId()).thenReturn(8);
        assertTrue(YoutubeRequestPlaylistChange.mayControl(this.room, this.tv, visitor));
    }

    @Test
    void deselectingThePlaylistStopsTheVideoForEveryoneOnce() {
        YoutubeRequestPlaylistChange.stop(this.room, this.tv);
        YoutubeRequestPlaylistChange.stop(this.room, this.tv);

        verify(this.tv).cancelAdvancement();
        verify(this.room).sendComposer(any(ServerMessage.class));
        assertNull(this.tv.currentVideo);
        assertNull(this.tv.currentPlaylist);
        assertEquals("", videoId(new YoutubeVideoComposer(TV_ID, null, false, 0).compose()));
    }

    private static String videoId(ServerMessage message) {
        ByteBuf body = message.get();
        body.skipBytes(10);
        byte[] text = new byte[body.readShort()];
        body.readBytes(text);
        return new String(text, StandardCharsets.UTF_8);
    }
}
