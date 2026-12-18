package polaris.messages.incoming.wiredofficial;

import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.messages.incoming.MessageHandler;

/**
 * The player skips the wired camera control (AIR 628, no fields). Accepted only while the camera is controlled and the
 * control allows skipping, or for a player who may change the room's wired outside playtest; the server then releases
 * the camera (op 70) and fires the skip triggers.
 */
public class SkipCameraControlEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        WiredCinematic.skip(this.currentRoom(), this.client.getUser());
    }
}
