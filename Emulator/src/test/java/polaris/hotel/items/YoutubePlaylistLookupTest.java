package polaris.hotel.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import org.junit.jupiter.api.Test;

/** Playlists are added for a furni type, but every TV looked for them under its own id. */
class YoutubePlaylistLookupTest {
    @Test
    void aTvFindsThePlaylistsOfItsFurniType() {
        YoutubeManager manager = new YoutubeManager();
        manager.addPlaylistToItem(10, new YoutubeManager.YoutubePlaylist("PL1", "a", "b", new ArrayList<>()));
        manager.addPlaylistToItem(900, new YoutubeManager.YoutubePlaylist("PL2", "a", "b", new ArrayList<>()));

        assertEquals("PL1", manager.getPlaylistsFor(10, 555).getFirst().getId());
        assertEquals("PL2", manager.getPlaylistsFor(11, 900).getFirst().getId());
        assertTrue(manager.getPlaylistsFor(12, 555).isEmpty());
    }
}
