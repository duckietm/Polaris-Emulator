package polaris.messages.incoming.rooms.items.youtube;

import java.util.ArrayList;
import java.util.Optional;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.items.YoutubeManager;
import polaris.hotel.items.interactions.InteractionYoutubeTV;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;
import polaris.messages.outgoing.rooms.items.youtube.YoutubeVideoComposer;
import polaris.threading.runnables.YoutubeAdvanceVideo;

public class YoutubeRequestPlaylistChange extends MessageHandler {
    /** The owner of the TV, the owner of the room it stands in, and staff. */
    static boolean mayControl(Room room, UserItem tv, User user) {
        return tv.getUserId() == user.getUserInfo().getId()
                || room.isOwner(user)
                || user.hasPermission(Permission.ACC_ANYROOMOWNER);
    }

    /** The playlist was deselected: the screen goes black for everyone, which an empty video id tells the client. */
    static void stop(Room room, InteractionYoutubeTV tv) {
        if (tv.currentVideo == null && tv.currentPlaylist == null) return;

        tv.cancelAdvancement();
        tv.currentVideo = null;
        tv.currentPlaylist = null;
        tv.startedWatchingAt = 0;
        tv.offset = 0;
        room.updateItem(tv);
        room.sendComposer(new YoutubeVideoComposer(tv.getId(), null, false, 0).compose());
    }

    @Override
    public void handle() throws Exception {
        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        String playlistId = RoomItemInputGuard.trimToMax(
                this.packet.readString(), RoomItemInputGuard.MAX_YOUTUBE_PLAYLIST_ID_LENGTH);

        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        User user = this.client.getUser();

        if (user == null) return;

        Room room = user.getUserInfo().getCurrentRoom();

        if (room == null) return;

        UserItem item = room.getUserItem(itemId);

        if (item == null || !(item instanceof InteractionYoutubeTV)) return;
        if (!mayControl(room, item, user)) return;

        if (playlistId.isEmpty()) {
            stop(room, (InteractionYoutubeTV) item);
            return;
        }

        ArrayList<YoutubeManager.YoutubePlaylist> playlists = Emulator.getGameEnvironment()
                .getItemManager()
                .getYoutubeManager()
                .getPlaylistsForItemId(item.getId());

        if (playlists == null) return;

        Optional<YoutubeManager.YoutubePlaylist> playlist =
                playlists.stream().filter(p -> p.getId().equals(playlistId)).findAny();

        if (playlist.isPresent()) {
            if (playlist.get().getVideos().isEmpty()) return;

            YoutubeManager.YoutubeVideo video = playlist.get().getVideos().getFirst();
            if (video == null) return;

            ((InteractionYoutubeTV) item).currentVideo = video;
            ((InteractionYoutubeTV) item).currentPlaylist = playlist.get();

            ((InteractionYoutubeTV) item).cancelAdvancement();
            // The new playlist starts playing now: the old clock made a fresh TV start at the end of its video
            // for later viewers, and a playlist picked while paused stayed paused.
            ((InteractionYoutubeTV) item).startedWatchingAt = WiredPlatform.unixTimestamp();
            ((InteractionYoutubeTV) item).offset = 0;
            ((InteractionYoutubeTV) item).playing = true;

            room.updateItem(item);
            room.sendComposer(new YoutubeVideoComposer(itemId, video, true, 0).compose());
            ((InteractionYoutubeTV) item).autoAdvance = Emulator.getThreading()
                    .run(new YoutubeAdvanceVideo((InteractionYoutubeTV) item), video.getDuration() * 1000L);

            item.needsUpdate(true);
        }
    }
}
