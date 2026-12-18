package polaris.messages.incoming.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.incoming.MessageHandler;

/** Wired UI get configuration (AIR 3257, ours 9487): {@code int furniId}; answered with 9486. */
public class WiredUIGetConfigurationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int furniId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        WiredUISupport.sendConfiguration(this.currentRoom(), this.client.getUser(), furniId);
    }

    @Override
    public int getRatelimit() {
        return 100;
    }
}
