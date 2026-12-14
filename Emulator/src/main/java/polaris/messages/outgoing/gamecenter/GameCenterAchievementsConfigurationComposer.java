package polaris.messages.outgoing.gamecenter;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;

public class GameCenterAchievementsConfigurationComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(2265);
        this.response.appendInt(0); // no game has game center achievements
        return this.response;
    }
}
