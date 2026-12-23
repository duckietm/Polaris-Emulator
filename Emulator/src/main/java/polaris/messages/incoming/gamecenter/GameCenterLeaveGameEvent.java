package polaris.messages.incoming.gamecenter;

import polaris.messages.incoming.MessageHandler;

public class GameCenterLeaveGameEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        // The hotel hosts no game of its own, so nothing needs an unload reply.
        this.packet.readInt(); // unloaded game type
    }
}
