package polaris.messages.incoming.gamecenter;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.gamecenter.GameCenterDirectoryStatusComposer;

/**
 * An AIR hub asks for the state of the game directory every time it opens. The hotel hosts no game of its own (they
 * are played on the website), so there is never a leave block and the games are not limited.
 */
public class GameCenterCheckDirectoryStatusEvent extends MessageHandler {
    static final int NO_BLOCK = 0;
    static final int GAMES_PLAYED_NOT_TRACKED = 0;
    static final int UNLIMITED = -1;

    @Override
    public void handle() throws Exception {
        if (this.client.getUser() == null) return;

        this.client.sendResponse(new GameCenterDirectoryStatusComposer(
                GameCenterDirectoryStatusComposer.STATUS_OK, NO_BLOCK, GAMES_PLAYED_NOT_TRACKED, UNLIMITED));
    }
}
