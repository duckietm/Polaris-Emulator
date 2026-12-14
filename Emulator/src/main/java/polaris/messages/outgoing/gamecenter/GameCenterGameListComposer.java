package polaris.messages.outgoing.gamecenter;

import polaris.Emulator;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class GameCenterGameListComposer extends MessageComposer {
    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.GameCenterGameListComposer);
        this.response.appendInt(1); // Count

        this.response.appendInt(0);
        this.response.appendString("snowwar");
        this.response.appendString("93d4f3");
        this.response.appendString("");
        this.response.appendString(Emulator.getConfig().getValue("images.gamecenter.snowwar"));
        this.response.appendString("");

        return this.response;
    }
}
