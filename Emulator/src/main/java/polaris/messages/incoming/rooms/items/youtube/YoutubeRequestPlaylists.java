package polaris.messages.incoming.rooms.items.youtube;

import java.util.ArrayList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.items.YoutubeManager;
import polaris.hotel.items.interactions.InteractionYoutubeTV;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.outgoing.handshake.ConnectionErrorComposer;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeDisplayListComposer;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeVideoComposer;

public class YoutubeRequestPlaylists extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(YoutubeRequestPlaylists.class);

    @Override
    public void handle() throws Exception {
        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());

        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        if (this.client.getUser().getUserInfo().getCurrentRoom() != null) {
            UserItem item = this.client.getUser().getUserInfo().getCurrentRoom().getUserItem(itemId);

            if (item instanceof InteractionYoutubeTV youtubeTv) {

                int furniItemId = item.getId();
                ArrayList<YoutubeManager.YoutubePlaylist> playlists = Emulator.getGameEnvironment()
                        .getItemManager()
                        .getYoutubeManager()
                        .getPlaylistsForItemId(furniItemId);

                if (playlists == null) {
                    LOGGER.error(
                            "No YouTube playlists loaded for item #{}. Check: 1) youtube_playlists table has entries with item_id={}, 2) youtube.apikey is set in emulator_settings, 3) playlist IDs are valid YouTube playlist IDs (start with PL)",
                            furniItemId,
                            furniItemId);
                    this.client.sendResponse(new ConnectionErrorComposer(1000));
                    return;
                }

                this.client.sendResponse(new YoutubeDisplayListComposer(itemId, playlists, youtubeTv.currentPlaylist));

                // The list clears the player, so a viewer opening the TV mid-video saw nothing until the next
                // video: send the one playing, at the point it has reached.
                if (youtubeTv.currentVideo != null) {
                    int position = youtubeTv.offset
                            + (youtubeTv.playing ? WiredPlatform.unixTimestamp() - youtubeTv.startedWatchingAt : 0);
                    this.client.sendResponse(
                            new YoutubeVideoComposer(itemId, youtubeTv.currentVideo, youtubeTv.playing, position));
                }
            }
        }
    }
}
