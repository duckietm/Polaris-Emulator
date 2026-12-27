package polaris.messages.incoming.rooms.items.jukebox;

import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.TraxManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.items.jukebox.JukeBoxPlayListComposer;

/** Header 1435: the jukebox's playlist. */
public class JukeBoxEventTwo extends MessageHandler {
    @Override
    public void handle() throws Exception {
        // Sent outside a room, this threw a NullPointerException logged with its stack trace.
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null) return;

        TraxManager traxManager = room.getTraxManager();
        this.client.sendResponse(new JukeBoxPlayListComposer(traxManager.getSongs(), traxManager.totalLength()));
    }
}
