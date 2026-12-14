package polaris.messages.incoming.gamecenter;

import polaris.messages.incoming.MessageHandler;

public class GameCenterLeaveGameEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        // SnowStorm leaves through its own packets; no game here needs an unload reply.
        this.packet.readInt(); // unloaded game type
    }
}
