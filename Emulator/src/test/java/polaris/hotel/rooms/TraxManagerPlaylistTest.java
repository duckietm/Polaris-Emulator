package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.SoundTrack;
import polaris.hotel.items.interactions.InteractionJukeBox;
import polaris.hotel.items.interactions.InteractionMusicDisc;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxNowPlayingMessageComposer;

class TraxManagerPlaylistTest {

    @Test
    void aPlaylistEmptiedWhilePlayingStopsInsteadOfDividingByZero() throws Exception {
        Room room = mock(Room.class);
        RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        when(specialTypes.getItemsOfType(InteractionJukeBox.class)).thenReturn(new HashSet<>());
        when(room.getRoomSpecialTypes()).thenReturn(specialTypes);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        TraxManager trax = new TraxManager(room, () -> connection);
        InteractionJukeBox jukeBox = mock(InteractionJukeBox.class);
        set(trax, "jukeBox", jukeBox);
        // The last disc was taken out by someone with rights while the room cycle was advancing:
        // the cycle computed (index + 1) % songs.size() on an empty list.
        set(trax, "currentlyPlaying", mock(InteractionMusicDisc.class));

        assertDoesNotThrow(trax::cycle);

        assertFalse(trax.isPlaying());
        verify(jukeBox).setExtradata("0");
    }

    @Test
    void aDiscAPluginKeepsInTheInventoryIsNotAddedToThePlaylist() throws Exception {
        Room room = mock(Room.class);
        RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        when(specialTypes.getItemsOfType(InteractionJukeBox.class)).thenReturn(new HashSet<>());
        when(room.getRoomSpecialTypes()).thenReturn(specialTypes);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        TraxManager trax = new TraxManager(room, () -> connection);
        set(trax, "jukeBox", mock(InteractionJukeBox.class));
        set(trax, "songsLimit", 10);

        InteractionMusicDisc disc = mock(InteractionMusicDisc.class);
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getInventory().getItemsComponent().tryRemoveUserItem(disc)).thenReturn(false);
        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        when(environment.getItemManager().getSoundTrack(anyInt())).thenReturn(mock(SoundTrack.class));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);

            trax.addSong(disc, user);
        }

        verify(connection, never()).prepareStatement("INSERT INTO trax_playlist (trax_item_id, item_id) VALUES (?, ?)");
    }

    @Test
    void removingADiscBeforeThePlayingOneKeepsThePlayingSong() throws Exception {
        Room room = mock(Room.class);
        RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        when(specialTypes.getItemsOfType(InteractionJukeBox.class)).thenReturn(new HashSet<>());
        when(room.getRoomSpecialTypes()).thenReturn(specialTypes);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        TraxManager trax = new TraxManager(room, () -> connection);
        set(trax, "jukeBox", mock(InteractionJukeBox.class));

        InteractionMusicDisc a = disc(1, 11);
        InteractionMusicDisc b = disc(2, 12);
        InteractionMusicDisc c = disc(3, 13);
        @SuppressWarnings("unchecked")
        java.util.List<InteractionMusicDisc> songs = (java.util.List<InteractionMusicDisc>) get(trax, "songs");
        songs.addAll(java.util.List.of(a, b, c));
        set(trax, "currentlyPlaying", b);
        set(trax, "playingIndex", 1);

        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        SoundTrack trackB = mock(SoundTrack.class);
        when(environment.getItemManager().getSoundTrack(anyInt())).thenReturn(mock(SoundTrack.class));
        when(environment.getItemManager().getSoundTrack(12)).thenReturn(trackB);
        when(environment.getUserManager().getUser(anyInt())).thenReturn(null);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
            emulator.when(Emulator::getThreading).thenReturn(mock(polaris.threading.ThreadPooling.class));

            trax.removeSong(1);

            // The playing song is still B, now at index 0: C was timed with B's length before and skipped.
            assertEquals(0, get(trax, "playingIndex"));
            assertSame(trackB, trax.currentSong());
        }
    }

    @Test
    void theJukeboxStartsAtTheAskedSongAndASecondUseStopsItWhateverSongIsAsked() throws Exception {
        Room room = mock(Room.class);
        TraxManager trax = playlist(room, disc(1, 11), disc(2, 12), disc(3, 13));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
            when(environment.getItemManager().getSoundTrack(anyInt())).thenReturn(mock(SoundTrack.class));
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);

            trax.toggle(3, null);
            assertFalse(trax.isPlaying(), "a place outside the playlist starts nothing");

            trax.toggle(2, null);
            assertEquals(2, get(trax, "playingIndex"));

            trax.toggle(1, null);
            assertFalse(trax.isPlaying());
        }
    }

    @Test
    void nowPlayingNamesTheSongThatFollows() throws Exception {
        Room room = mock(Room.class);
        TraxManager trax = playlist(room, disc(1, 11), disc(2, 12));
        List<int[]> sent = new ArrayList<>();

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedConstruction<JukeBoxNowPlayingMessageComposer> composers = mockConstruction(
                        JukeBoxNowPlayingMessageComposer.class,
                        (mock, context) -> sent.add(context.arguments().stream()
                                .skip(1)
                                .mapToInt(argument -> (Integer) argument)
                                .toArray()))) {
            GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
            when(environment.getItemManager().getSoundTrack(anyInt())).thenReturn(mock(SoundTrack.class));
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);

            trax.play(0);
            trax.play(1);
        }

        assertArrayEquals(new int[] {0, 12, 1, 0}, sent.get(0));
        assertArrayEquals(new int[] {1, 11, 0, 0}, sent.get(1));
    }

    private static TraxManager playlist(Room room, InteractionMusicDisc... discs) throws Exception {
        RoomSpecialTypes specialTypes = mock(RoomSpecialTypes.class);
        when(specialTypes.getItemsOfType(InteractionJukeBox.class)).thenReturn(new HashSet<>());
        when(room.getRoomSpecialTypes()).thenReturn(specialTypes);
        Connection connection = mock(Connection.class);
        PreparedStatement statement = mock(PreparedStatement.class);
        when(statement.executeQuery()).thenReturn(mock(ResultSet.class));
        when(connection.prepareStatement(anyString())).thenReturn(statement);

        TraxManager trax = new TraxManager(room, () -> connection);
        set(trax, "jukeBox", mock(InteractionJukeBox.class));
        @SuppressWarnings("unchecked")
        List<InteractionMusicDisc> songs = (List<InteractionMusicDisc>) get(trax, "songs");
        songs.addAll(List.of(discs));
        return trax;
    }

    private static InteractionMusicDisc disc(int id, int songId) {
        InteractionMusicDisc disc = mock(InteractionMusicDisc.class);
        when(disc.getId()).thenReturn(id);
        when(disc.getSongId()).thenReturn(songId);
        return disc;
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
