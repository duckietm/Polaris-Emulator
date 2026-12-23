package polaris.messages.incoming.gamecenter;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.gamecenter.GameCenterAccountInfoComposer;

public class GameCenterRequestAccountStatusEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int gameId = this.packet.readInt();

        if (this.client.getUser() == null) {
            return;
        }

        // AIR games_main footer: -1 means unlimited and hides the counter. The games are played on the website,
        // which keeps its own limits.
        this.client.sendResponse(new GameCenterAccountInfoComposer(gameId, -1));
    }
}
