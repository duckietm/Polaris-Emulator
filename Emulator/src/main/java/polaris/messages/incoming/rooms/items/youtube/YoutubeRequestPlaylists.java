package polaris.messages.incoming.rooms.items.youtube;

import java.util.ArrayList;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.items.YoutubeManager;
import polaris.hotel.items.interactions.InteractionYoutubeTV;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeDisplayListComposer;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeVideoComposer;

public class YoutubeRequestPlaylists extends MessageHandler {

    @Override
    public void handle() throws Exception {
        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());

        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        if (this.client.getUser().getUserInfo().getCurrentRoom() != null) {
            UserItem item = this.client.getUser().getUserInfo().getCurrentRoom().getUserItem(itemId);

            if (item instanceof InteractionYoutubeTV youtubeTv) {

                ArrayList<YoutubeManager.YoutubePlaylist> playlists = Emulator.getGameEnvironment()
                        .getItemManager()
                        .getYoutubeManager()
                        .getPlaylistsFor(item.getBaseItem().getId(), item.getId());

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
