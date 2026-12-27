package polaris.hotel.rooms;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.core.Disposable;
import polaris.hotel.achievements.AchievementManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.SoundTrack;
import polaris.hotel.items.interactions.InteractionJukeBox;
import polaris.hotel.items.interactions.InteractionMusicDisc;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.inventory.RemoveUserItemComposer;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxMySongsComposer;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxNowPlayingMessageComposer;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxPlayListComposer;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxPlaylistFullComposer;

public class TraxManager implements Disposable {
    public static volatile int NORMAL_JUKEBOX_LIMIT = 10;
    public static volatile int LARGE_JUKEBOX_LIMIT = 20;

    static final String OWNER_ONLY_SETTING = "hotel.jukebox.owner.only.enabled";

    private static final Logger LOGGER = LoggerFactory.getLogger(TraxManager.class);
    private final Room room;
    private final RoomDependencies.ConnectionProvider database;
    private InteractionJukeBox jukeBox;
    private final List<InteractionMusicDisc> songs = new ArrayList<>(0);
    private int totalLength = 0;
    private int startedTimestamp = 0;
    private long startedMillis = 0;
    private InteractionMusicDisc currentlyPlaying = null;
    private int playingIndex = 0;
    private int cycleStartedTimestamp = 0;
    private User starter = null;
    private int songsLimit = 0;
    private int savedDiscId = 0;
    private int savedPositionMillis = 0;

    private boolean disposed = false;

    public TraxManager(Room room) {
        this(room, RoomDependencies.runtime().database());
    }

    TraxManager(Room room, RoomDependencies.ConnectionProvider database) {
        this.room = room;
        this.database = Objects.requireNonNull(database, "database");

        // Check if room has a Jukebox already on DB
        this.jukeBox = this.inRoom(this.loadRoomJukebox());

        if (this.jukeBox == null) {
            // Check again if there's a jukebox on room but has not been saved on DB before
            this.jukeBox = this.otherJukebox(null);

            if (this.jukeBox != null) {
                this.saveRoomJukebox(this.jukeBox);
                this.loadPlaylist();
                this.songsLimit = this.getSongsLimit(this.jukeBox);
            }
        } else {
            this.loadPlaylist();
            this.songsLimit = this.getSongsLimit(this.jukeBox);
        }
    }

    /**
     * The room's own instance of the jukebox. The one read from the database is a copy that never moves with the furni:
     * starting the music showed the jukebox at the place it stood when the room loaded.
     */
    private InteractionJukeBox inRoom(InteractionJukeBox saved) {
        if (saved == null) return null;

        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionJukeBox.class)) {
            if (item.getId() == saved.getId()) return (InteractionJukeBox) item;
        }

        return null;
    }

    /** A jukebox of the room other than the given one: rooms from before sound machines played hold several. */
    private InteractionJukeBox otherJukebox(InteractionJukeBox jukeBox) {
        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionJukeBox.class)) {
            if (jukeBox == null || item.getId() != jukeBox.getId()) return (InteractionJukeBox) item;
        }

        return null;
    }

    private boolean saveRoomJukebox(InteractionJukeBox jukeBox) {
        try (Connection connection = this.database.openConnection();
                PreparedStatement delete = connection.prepareStatement("DELETE FROM room_trax WHERE room_id = ?");
                PreparedStatement insert =
                        connection.prepareStatement("INSERT INTO room_trax (room_id, trax_item_id) VALUES (?, ?)")) {
            delete.setInt(1, this.room.getId());
            delete.execute();
            insert.setInt(1, this.room.getId());
            insert.setInt(2, jukeBox.getId());
            insert.execute();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return false;
        }
    }

    /** Goes on with the song the jukebox played when the room unloaded, at the second it had reached. */
    synchronized void restore() {
        if (this.room.isJukeboxActive()) {
            if (this.jukeBox != null && !this.songs.isEmpty()) {
                int index = this.songs.indexOf(this.getSong(this.savedDiscId));
                this.play(Math.max(0, index), null, index < 0 ? 0 : this.savedPositionMillis);
            } else {
                this.room.setJukeBoxActive(false);
            }
        }

        for (UserItem item : this.room.getRoomSpecialTypes().getItemsOfType(InteractionJukeBox.class)) {
            String state = this.isPlaying() && item == this.jukeBox ? "1" : "0";

            if (!state.equals(item.getExtradata())) {
                item.setExtradata(state);
                this.room.updateItem(item);
            }
        }
    }

    private void savePosition() {
        try (Connection connection = this.database.openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE room_trax SET playing_item_id = ?, playing_position_ms = ? WHERE room_id = ?")) {
            statement.setInt(1, this.currentlyPlaying.getId());
            statement.setInt(2, this.elapsedMillis());
            statement.setInt(3, this.room.getId());
            statement.execute();
        } catch (SQLException | RuntimeException e) {
            LOGGER.error("Could not save the song of the jukebox in room {}", this.room.getId(), e);
        }
    }

    /**
     * Whether the user may add and remove discs, on top of having rights: anyone, or with {@link #OWNER_ONLY_SETTING}
     * on only the owner of the jukebox.
     */
    public boolean mayChangePlaylist(User user) {
        InteractionJukeBox current = this.jukeBox;
        if (current == null || current.getUserId() == user.getUserInfo().getId()) return true;

        ConfigurationManager configuration = WiredPlatform.configuration();
        return configuration == null || !configuration.getBoolean(OWNER_ONLY_SETTING, false);
    }

    public InteractionJukeBox loadRoomJukebox() {
        try (Connection connection = this.database.openConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM room_trax WHERE room_id = ?")) {
            statement.setInt(1, this.room.getId());
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    this.savedDiscId = set.getInt("playing_item_id");
                    this.savedPositionMillis = set.getInt("playing_position_ms");

                    UserItem jukebox =
                            Emulator.getGameEnvironment().getItemManager().loadUserItem(set.getInt("trax_item_id"));
                    if (jukebox != null) {
                        if (!(jukebox instanceof InteractionJukeBox)) {
                            return null;
                        } else {
                            return (InteractionJukeBox) jukebox;
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }

        return null;
    }

    // The playlist is changed by the packets of anyone with rights and read by the room cycle: every
    // method that touches songs, totalLength or playingIndex holds this object's monitor.

    public synchronized void loadPlaylist() {
        if (this.jukeBox == null) return;

        this.songs.clear();
        this.totalLength = 0;

        try (Connection connection = this.database.openConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM trax_playlist WHERE trax_item_id = ?")) {
            statement.setInt(1, this.jukeBox.getId());
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    UserItem musicDisc =
                            Emulator.getGameEnvironment().getItemManager().loadUserItem(set.getInt("item_id"));
                    if (musicDisc != null) {
                        if (!(musicDisc instanceof InteractionMusicDisc) || musicDisc.getRoomId() != -1) {
                            this.deleteSongFromCurrentPlaylist(this.jukeBox.getId(), musicDisc.getId());
                        } else {
                            SoundTrack track = Emulator.getGameEnvironment()
                                    .getItemManager()
                                    .getSoundTrack(((InteractionMusicDisc) musicDisc).getSongId());

                            if (track != null) {
                                this.songs.add((InteractionMusicDisc) musicDisc);
                                this.totalLength += track.getLength();
                            }
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public static void deleteSongFromPlaylist(int jukebox_id, int song_id) {
        deleteSongFromPlaylist(jukebox_id, song_id, RoomDependencies.runtime().database());
    }

    private void deleteSongFromCurrentPlaylist(int jukeboxId, int songId) {
        deleteSongFromPlaylist(jukeboxId, songId, this.database);
    }

    private static void deleteSongFromPlaylist(
            int jukeboxId, int songId, RoomDependencies.ConnectionProvider database) {
        try (Connection connection = database.openConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "DELETE FROM trax_playlist WHERE trax_item_id = ? AND item_id = ? LIMIT 1")) {
            statement.setInt(1, jukeboxId);
            statement.setInt(2, songId);
            statement.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public synchronized void addTraxOnRoom(InteractionJukeBox jukeBox) {
        if (this.jukeBox != null || !this.saveRoomJukebox(jukeBox)) return;

        this.jukeBox = jukeBox;
        this.loadPlaylist();
        this.songsLimit = this.getSongsLimit(this.jukeBox);
    }

    public synchronized void removeTraxOnRoom(InteractionJukeBox jukeBox) {
        if (this.jukeBox == null || this.jukeBox.getId() != jukeBox.getId()) return;

        try (Connection connection = this.database.openConnection();
                PreparedStatement statement_1 =
                        connection.prepareStatement("DELETE FROM room_trax WHERE room_id = ?")) {
            statement_1.setInt(1, this.room.getId());
            statement_1.execute();
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
            return;
        }

        this.stop();
        this.jukeBox = null;
        this.songs.clear();
        this.totalLength = 0;

        InteractionJukeBox other = this.otherJukebox(jukeBox);
        if (other != null) {
            this.addTraxOnRoom(other);
            this.room.sendComposer(new JukeBoxPlayListComposer(this.songs, this.totalLength).compose());
        }
    }

    public synchronized void cycle() {
        if (this.isPlaying()) {
            if (this.songs.isEmpty()) {
                this.stop();
                return;
            }

            if (this.timePlaying() >= this.totalLength) {
                this.play(0);
                // restart
            }

            if (this.currentSong() != null
                    && Emulator.getIntUnixTimestamp()
                            >= this.startedTimestamp + this.currentSong().getLength()) {
                this.play((this.playingIndex + 1) % this.songs.size());
            }
        }
    }

    public void play(int index) {
        this.play(index, null);
    }

    public synchronized void play(int index, User starter) {
        this.play(index, starter, 0);
    }

    private void play(int index, User starter, int positionMillis) {
        if (this.currentlyPlaying == null) {
            this.jukeBox.setExtradata("1");
            this.room.updateItem(this.jukeBox);
        }

        if (!this.songs.isEmpty()) {
            index = index % this.songs.size();

            this.currentlyPlaying = this.songs.get(index);

            if (this.currentlyPlaying != null) {
                this.room.setJukeBoxActive(true);
                this.startedTimestamp = Emulator.getIntUnixTimestamp() - positionMillis / 1000;
                this.startedMillis = System.currentTimeMillis() - positionMillis;
                this.playingIndex = index;

                if (starter != null) {
                    this.starter = starter;
                    this.cycleStartedTimestamp = Emulator.getIntUnixTimestamp();
                }
            }

            this.room.sendComposer(this.nowPlaying(positionMillis).compose());
        } else {
            this.stop();
        }
    }

    /**
     * The jukebox was used: a playing one stops, a silent one starts at the asked place of the playlist. A place that
     * is not in the playlist starts nothing.
     */
    public synchronized void toggle(int index, User starter) {
        if (this.jukeBox == null) return;

        if (this.isPlaying()) {
            this.stop();
        } else if (index >= 0 && index < this.songs.size()) {
            this.play(index, starter);
        }
    }

    /** The song that plays now, how far it is, and the song and place that follow, so clients can load it ahead. */
    private JukeBoxNowPlayingMessageComposer nowPlaying(int elapsedMillis) {
        int nextIndex = this.songs.isEmpty() ? this.playingIndex : (this.playingIndex + 1) % this.songs.size();
        InteractionMusicDisc next = this.songs.isEmpty() ? this.currentlyPlaying : this.songs.get(nextIndex);

        return new JukeBoxNowPlayingMessageComposer(
                Emulator.getGameEnvironment().getItemManager().getSoundTrack(this.currentlyPlaying.getSongId()),
                this.playingIndex,
                next.getSongId(),
                nextIndex,
                elapsedMillis);
    }

    private int elapsedMillis() {
        return (int) Math.max(0, System.currentTimeMillis() - this.startedMillis);
    }

    public synchronized void stop() {
        if (this.starter != null && this.cycleStartedTimestamp > 0) {
            AchievementManager.progressAchievement(
                    this.starter,
                    Emulator.getGameEnvironment().getAchievementManager().getAchievement("MusicPlayer"),
                    (Emulator.getIntUnixTimestamp() - cycleStartedTimestamp) / 60);
        }

        this.room.setJukeBoxActive(false);
        this.currentlyPlaying = null;
        this.startedTimestamp = 0;
        this.startedMillis = 0;
        this.cycleStartedTimestamp = 0;
        this.starter = null;
        this.playingIndex = 0;

        this.jukeBox.setExtradata("0");
        this.room.updateItem(this.jukeBox);

        this.room.sendComposer(new JukeBoxNowPlayingMessageComposer(null, -1, 0).compose());
    }

    public synchronized SoundTrack currentSong() {
        if (!this.songs.isEmpty() && this.playingIndex < this.songs.size()) {
            return Emulator.getGameEnvironment()
                    .getItemManager()
                    .getSoundTrack(this.songs.get(this.playingIndex).getSongId());
        }
        return null;
    }

    public synchronized void addSong(InteractionMusicDisc musicDisc, User user) {
        if (this.jukeBox == null) return;

        if (this.songsLimit < this.songs.size() + 1) {
            user.getClient().sendResponse(new JukeBoxPlaylistFullComposer());
            return;
        }

        SoundTrack track = Emulator.getGameEnvironment().getItemManager().getSoundTrack(musicDisc.getSongId());

        if (track != null) {
            // Out of the inventory first: a disc a plugin keeps there would play here and stay the user's as well.
            if (!user.getInventory().getItemsComponent().tryRemoveUserItem(musicDisc)) return;

            // Saved first: a disc that failed to save stayed in the playing list until the room unloaded.
            try (Connection connection = this.database.openConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "INSERT INTO trax_playlist (trax_item_id, item_id) VALUES (?, ?)")) {
                statement.setInt(1, this.jukeBox.getId());
                statement.setInt(2, musicDisc.getId());
                statement.execute();
            } catch (SQLException e) {
                LOGGER.error("Caught SQL exception", e);
                user.getInventory().getItemsComponent().addItem(musicDisc);
                return;
            }

            this.totalLength += track.getLength();
            this.songs.add(musicDisc);

            this.room.sendComposer(new JukeBoxPlayListComposer(this.songs, this.totalLength).compose());

            musicDisc.setRoomId(-1);
            musicDisc.needsUpdate(true);
            Emulator.getThreading().run(musicDisc);

            user.getClient().sendResponse(new RemoveUserItemComposer(musicDisc.getGiftAdjustedId()));
        }

        this.sendUpdatedSongList();
    }

    public synchronized void removeSong(int itemId) {
        if (this.songs.isEmpty()) return;

        InteractionMusicDisc musicDisc = this.getSong(itemId);

        if (musicDisc != null) {
            int removedIndex = this.songs.indexOf(musicDisc);
            this.songs.remove(musicDisc);

            // A disc before the playing one shifts it down: the index then pointed at the next song, which was
            // timed with that song's length and skipped, while the playing one came again.
            boolean moved = this.isPlaying()
                    && this.currentlyPlaying != musicDisc
                    && removedIndex >= 0
                    && removedIndex < this.playingIndex;
            if (moved) {
                this.playingIndex--;
            }

            deleteSongFromCurrentPlaylist(this.jukeBox.getId(), itemId);

            // A disc whose song was deleted has no track: it still comes out of the jukebox.
            SoundTrack track = Emulator.getGameEnvironment().getItemManager().getSoundTrack(musicDisc.getSongId());
            if (track != null) {
                this.totalLength -= track.getLength();
            }
            if (this.currentlyPlaying == musicDisc) {
                this.play(this.playingIndex);
            }

            this.room.sendComposer(new JukeBoxPlayListComposer(this.songs, this.totalLength).compose());

            if (moved) {
                this.room.sendComposer(this.nowPlaying(this.elapsedMillis()).compose());
            }

            musicDisc.setRoomId(0);
            musicDisc.needsUpdate(true);
            Emulator.getThreading().run(musicDisc);

            User owner = Emulator.getGameEnvironment().getUserManager().getUser(musicDisc.getUserId());

            if (owner != null) {
                owner.getInventory().getItemsComponent().addItem(musicDisc);

                GameClient client = owner.getClient();
                if (client != null) {
                    client.sendResponse(new AddUserItemComposer(musicDisc));
                    client.sendResponse(new InventoryRefreshComposer());
                }
            }
        }

        this.sendUpdatedSongList();
    }

    public static void removeAllSongs(InteractionJukeBox jukebox) {
        try (Connection connection = RoomDependencies.runtime().database().openConnection();
                PreparedStatement statement =
                        connection.prepareStatement("SELECT * FROM trax_playlist WHERE trax_item_id = ?")) {
            statement.setInt(1, jukebox.getId());
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    UserItem musicDisc =
                            Emulator.getGameEnvironment().getItemManager().loadUserItem(set.getInt("item_id"));
                    deleteSongFromPlaylist(jukebox.getId(), set.getInt("item_id"));

                    if (musicDisc != null) {
                        if (musicDisc instanceof InteractionMusicDisc && musicDisc.getRoomId() == -1) {
                            musicDisc.setRoomId(0);
                            musicDisc.needsUpdate(true);
                            Emulator.getThreading().run(musicDisc);

                            User owner = Emulator.getGameEnvironment()
                                    .getUserManager()
                                    .getUser(musicDisc.getUserId());

                            if (owner != null) {
                                owner.getInventory().getItemsComponent().addItem(musicDisc);

                                GameClient client = owner.getClient();
                                if (client != null) {
                                    client.sendResponse(new AddUserItemComposer(musicDisc));
                                    client.sendResponse(new InventoryRefreshComposer());
                                }
                            }
                        }
                    }
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Caught SQL exception", e);
        }
    }

    public synchronized List<SoundTrack> soundTrackList() {
        List<SoundTrack> trax = new ArrayList<>(this.songs.size());

        for (InteractionMusicDisc musicDisc : this.songs) {
            SoundTrack track = Emulator.getGameEnvironment().getItemManager().getSoundTrack(musicDisc.getSongId());

            if (track != null) {
                trax.add(track);
            }
        }

        return trax;
    }

    public List<InteractionMusicDisc> myList(User user) {
        return user.getInventory().getItemsComponent().getItems().values().stream()
                .filter(i -> i instanceof InteractionMusicDisc && i.getRoomId() == 0)
                .map(i -> (InteractionMusicDisc) i)
                .collect(Collectors.toList());
    }

    public synchronized InteractionMusicDisc getSong(int itemId) {
        for (InteractionMusicDisc musicDisc : this.songs) {
            if (musicDisc != null && musicDisc.getId() == itemId) {
                return musicDisc;
            }
        }

        return null;
    }

    public int getSongsLimit(InteractionJukeBox jukeBox) {
        if ("jukebox_big".equals(jukeBox.getBaseItem().getName())) {
            return LARGE_JUKEBOX_LIMIT;
        }
        return NORMAL_JUKEBOX_LIMIT;
    }

    public synchronized void updateCurrentPlayingSong(User user) {
        if (this.isPlaying()) {
            user.getClient().sendResponse(this.nowPlaying(this.elapsedMillis()));
        } else {
            user.getClient().sendResponse(new JukeBoxNowPlayingMessageComposer(null, -1, 0));
        }
    }

    public void sendUpdatedSongList() {
        this.room.getUsers().forEach(h -> {
            GameClient client = h.getClient();

            if (client != null) {
                client.sendResponse(new JukeBoxMySongsComposer(this.myList(h)));
            }
        });
    }

    public synchronized int timePlaying() {
        return Emulator.getIntUnixTimestamp() - this.startedTimestamp;
    }

    public synchronized int totalLength() {
        return this.totalLength;
    }

    public synchronized List<InteractionMusicDisc> getSongs() {
        return this.songs;
    }

    public synchronized boolean isPlaying() {
        return this.currentlyPlaying != null;
    }

    public int getSongsLimit() {
        return this.songsLimit;
    }

    public InteractionJukeBox getJukeBox() {
        return this.jukeBox;
    }

    @Override
    public synchronized void dispose() {
        if (!this.disposed && this.jukeBox != null && this.isPlaying()) this.savePosition();

        this.disposed = true;
    }

    @Override
    public boolean disposed() {
        return this.disposed;
    }
}
