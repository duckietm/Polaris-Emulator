package polaris.messages.incoming.quests;

import polaris.Emulator;
import polaris.messages.incoming.MessageHandler;

/** OpenQuestTracker (2750, AIR's get current quest): the tracked quest, or the next one of the chain just completed. */
public class OpenQuestTrackerEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Emulator.getGameEnvironment().getQuestManager().openTracker(this.client.getUser());
    }
}
