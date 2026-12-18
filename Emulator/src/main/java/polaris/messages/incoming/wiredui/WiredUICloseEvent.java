package polaris.messages.incoming.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.incoming.MessageHandler;

/**
 * Wired UI close (AIR 727): {@code int furniId}. The official client sends a close as input {@code close} instead;
 * this is taken as the same input, without an answer.
 */
public class WiredUICloseEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int furniId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        WiredUISupport.handleClose(this.currentRoom(), this.client.getUser(), furniId);
    }
}
