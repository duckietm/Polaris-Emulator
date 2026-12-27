package polaris.messages.incoming.users;

import polaris.messages.incoming.MessageHandler;

/**
 * The player answered the guide advertisement of the talent track (AIR 2084): both its buttons, taking the tour and
 * turning it down, report it as read. It counts once, however often the client sends it.
 */
public class GuideAdvertisementReadEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        UserActivityEvent.claimOnce(this.client.getUser(), "GuideAdvertisementReader");
    }
}
