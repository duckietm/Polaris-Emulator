package polaris.messages.incoming.wiredofficial;

import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.messages.incoming.MessageHandler;

/**
 * A wired cinematic speech bubble ended in the client (AIR 1992): {@code int roomId, int speechId, int result} (0 next,
 * 1 timeout, 2 cancel). The client sends it once per bubble; unknown ids and repeats are ignored.
 */
public class CinematicSpeechCompletedEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();
        int speechId = this.packet.readInt();
        int result = this.packet.readInt();
        WiredCinematic.speechCompleted(this.currentRoom(), this.client.getUser(), roomId, speechId, result);
    }
}
