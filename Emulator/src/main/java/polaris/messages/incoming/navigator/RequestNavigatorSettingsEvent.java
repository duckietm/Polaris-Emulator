package polaris.messages.incoming.navigator;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.navigator.NewNavigatorEventCategoriesComposer;
import polaris.messages.outgoing.navigator.NewNavigatorSettingsComposer;

public class RequestNavigatorSettingsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {

        this.client.sendResponse(
                new NewNavigatorSettingsComposer(this.client.getUser().getUserStats().navigatorWindowSettings));
        // 1782 is the client's "get event categories": the room ads page needs them before the navigator opens.
        this.client.sendResponse(new NewNavigatorEventCategoriesComposer());
    }
}
