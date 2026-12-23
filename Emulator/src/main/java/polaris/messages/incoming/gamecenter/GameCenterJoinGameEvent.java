package polaris.messages.incoming.gamecenter;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.gamecenter.Game2GameNotFoundComposer;

public class GameCenterJoinGameEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.packet.readInt(); // game type

        // AIR Game2GameNotFound (444): the hotel hosts no game of its own (SnowStorm, FastFood and the others are
        // played on the website), so the hub stops waiting instead of hanging on "joining".
        this.client.sendResponse(new Game2GameNotFoundComposer());
    }
}
