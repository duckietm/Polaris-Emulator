package polaris.messages.incoming.rooms.items.jukebox;

import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.TraxManager;
import polaris.messages.incoming.MessageHandler;

/** Header 1325: the song the room plays now. Only this one makes the client start or move the music. */
public class JukeBoxRequestPlayListEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null) return;

        TraxManager traxManager = room.getTraxManager();
        traxManager.updateCurrentPlayingSong(this.client.getUser());
    }
}
