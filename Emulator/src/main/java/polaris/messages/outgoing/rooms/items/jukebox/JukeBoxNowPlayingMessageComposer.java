package polaris.messages.outgoing.rooms.items.jukebox;

import polaris.hotel.items.SoundTrack;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class JukeBoxNowPlayingMessageComposer extends MessageComposer {
    private final SoundTrack track;
    private final int playListId;
    private final int nextSongId;
    private final int nextPosition;
    private final int msPlayed;

    public JukeBoxNowPlayingMessageComposer(SoundTrack track, int playListId, int msPlayed) {
        this(track, playListId, track != null ? track.getId() : -1, playListId, msPlayed);
    }

    public JukeBoxNowPlayingMessageComposer(
            SoundTrack track, int playListId, int nextSongId, int nextPosition, int msPlayed) {
        this.track = track;
        this.playListId = playListId;
        this.nextSongId = nextSongId;
        this.nextPosition = nextPosition;
        this.msPlayed = msPlayed;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.JukeBoxNowPlayingMessageComposer);

        if (this.track != null) {
            this.response.appendInt(this.track.getId());
            this.response.appendInt(this.playListId);
            this.response.appendInt(this.nextSongId);
            this.response.appendInt(this.nextPosition);
            this.response.appendInt(this.msPlayed);
        } else {
            this.response.appendInt(-1);
            this.response.appendInt(-1);
            this.response.appendInt(-1);
            this.response.appendInt(-1);
            this.response.appendInt(-1);
        }
        return this.response;
    }

    public SoundTrack getTrack() {
        return track;
    }

    public int getPlayListId() {
        return playListId;
    }

    public int getMsPlayed() {
        return msPlayed;
    }
}
