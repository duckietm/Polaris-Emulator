package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.intThat;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.SoundTrack;
import polaris.hotel.items.interactions.InteractionJukeBox;
import polaris.hotel.items.interactions.InteractionMusicDisc;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/** The jukebox goes on with its song after a room reload, and who may change its playlist. */
class TraxManagerRestoreTest {

    private static final int NOW = 1_000_000;

    private final Room room = mock(Room.class);
    private final InteractionJukeBox jukeBox = jukeBox(50, 7);
    private final Connection connection = mock(Connection.class);
    private final PreparedStatement statement = mock(PreparedStatement.class);
    private final ResultSet saved = mock(ResultSet.class);
    private final GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
    private final Set<UserItem> placed = new LinkedHashSet<>(List.of(this.jukeBox));
    private MockedStatic<Emulator> emulator;

    @BeforeEach
    void setUp() throws Exception {
        RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        when(specialTypes.getItemsOfType(InteractionJukeBox.class)).thenReturn(this.placed);
        when(this.room.getRoomSpecialTypes()).thenReturn(specialTypes);
        when(this.room.getId()).thenReturn(3);
        when(this.connection.prepareStatement(anyString())).thenReturn(this.statement);
        when(this.statement.executeQuery()).thenReturn(mock(ResultSet.class));

        PreparedStatement load = mock(PreparedStatement.class);
        when(this.connection.prepareStatement("SELECT * FROM room_trax WHERE room_id = ?"))
                .thenReturn(load);
        when(load.executeQuery()).thenReturn(this.saved);
        when(this.saved.next()).thenReturn(true, false);
        when(this.saved.getInt("trax_item_id")).thenReturn(50);

        InteractionJukeBox copy = jukeBox(50, 7);
        when(this.environment.getItemManager().loadUserItem(50)).thenReturn(copy);
        when(this.environment.getItemManager().getSoundTrack(anyInt())).thenReturn(mock(SoundTrack.class));

        this.emulator = mockStatic(Emulator.class);
        this.emulator.when(Emulator::getGameEnvironment).thenReturn(this.environment);
        this.emulator.when(Emulator::getIntUnixTimestamp).thenReturn(NOW);
    }

    @AfterEach
    void tearDown() {
        this.emulator.close();
    }

    @Test
    void theSavedSongGoesOnWhereItWas() throws Exception {
        when(this.room.isJukeboxActive()).thenReturn(true);
        when(this.saved.getInt("playing_item_id")).thenReturn(2);
        when(this.saved.getInt("playing_position_ms")).thenReturn(42_500);
        TraxManager trax = this.trax(disc(1), disc(2), disc(3));

        trax.restore();

        assertTrue(trax.isPlaying());
        assertEquals(1, get(trax, "playingIndex"));
        assertEquals(NOW - 42, get(trax, "startedTimestamp"));
        assertSame(this.jukeBox, trax.getJukeBox(), "the furni of the room, not a copy that never moves");
        verify(this.jukeBox, atLeastOnce()).setExtradata("1");
    }

    @Test
    void aSongThatIsNoLongerInThePlaylistStartsThePlaylistOver() throws Exception {
        when(this.room.isJukeboxActive()).thenReturn(true);
        when(this.saved.getInt("playing_item_id")).thenReturn(99);
        when(this.saved.getInt("playing_position_ms")).thenReturn(42_500);
        TraxManager trax = this.trax(disc(1), disc(2));

        trax.restore();

        assertEquals(0, get(trax, "playingIndex"));
        assertEquals(NOW, get(trax, "startedTimestamp"));
    }

    @Test
    void aSilentJukeboxStaysSilentAndShowsIt() throws Exception {
        when(this.jukeBox.getExtradata()).thenReturn("1");
        TraxManager trax = this.trax(disc(1));

        trax.restore();

        assertFalse(trax.isPlaying());
        verify(this.jukeBox).setExtradata("0");
    }

    @Test
    void theUnloadSavesTheSongAndItsPlaceOnlyWhilePlaying() throws Exception {
        TraxManager trax = this.trax(disc(1), disc(2));
        trax.dispose();
        verify(this.connection, never()).prepareStatement(contains("playing_item_id"));

        trax = this.trax(disc(1), disc(2));
        trax.play(1);
        set(trax, "startedMillis", System.currentTimeMillis() - 30_000);
        PreparedStatement save = mock(PreparedStatement.class);
        when(this.connection.prepareStatement(contains("playing_item_id"))).thenReturn(save);

        trax.dispose();

        verify(save).setInt(1, 2);
        verify(save).setInt(eq(2), intThat(position -> position >= 30_000 && position < 40_000));
        verify(save).setInt(3, 3);
        verify(save).execute();
    }

    @Test
    void anotherMachineOfTheRoomTakesOverWhenThePlayingOneIsPickedUp() throws Exception {
        InteractionJukeBox other = jukeBox(51, 7);
        this.placed.add(other);
        TraxManager trax = this.trax(disc(1));

        trax.removeTraxOnRoom(this.jukeBox);

        assertSame(other, trax.getJukeBox());
        assertTrue(trax.getSongs().isEmpty(), "each machine has its own playlist");
        assertEquals(0, trax.totalLength());
    }

    @Test
    void theOwnerOnlySettingIsOffByDefaultAndKeepsOthersOutWhenOn() throws Exception {
        TraxManager trax = this.trax(disc(1));
        ConfigurationManager configuration = mock(ConfigurationManager.class);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            assertTrue(trax.mayChangePlaylist(user(8)));

            when(configuration.getBoolean(TraxManager.OWNER_ONLY_SETTING, false))
                    .thenReturn(true);
            assertFalse(trax.mayChangePlaylist(user(8)));
            assertTrue(trax.mayChangePlaylist(user(7)));
        }
    }

    private TraxManager trax(InteractionMusicDisc... discs) throws Exception {
        TraxManager trax = new TraxManager(this.room, () -> this.connection);
        trax.getSongs().addAll(List.of(discs));
        return trax;
    }

    private static InteractionJukeBox jukeBox(int id, int ownerId) {
        InteractionJukeBox jukeBox = mock(InteractionJukeBox.class, RETURNS_DEEP_STUBS);
        when(jukeBox.getId()).thenReturn(id);
        when(jukeBox.getUserId()).thenReturn(ownerId);
        return jukeBox;
    }

    private static InteractionMusicDisc disc(int id) {
        InteractionMusicDisc disc = mock(InteractionMusicDisc.class);
        when(disc.getId()).thenReturn(id);
        when(disc.getSongId()).thenReturn(id + 10);
        return disc;
    }

    private static User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        return user;
    }

    private static Object get(TraxManager trax, String name) throws Exception {
        Field field = TraxManager.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(trax);
    }

    private static void set(TraxManager trax, String name, Object value) throws Exception {
        Field field = TraxManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(trax, value);
    }
}
