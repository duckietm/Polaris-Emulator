package polaris.messages.outgoing.gamecenter;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** The games the hotel hosts itself: none, they are played on the website. */
public class GameCenterGameListComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GameCenterGameListComposer);
        this.response.appendInt(0); // Count

        return this.response;
    }
}
