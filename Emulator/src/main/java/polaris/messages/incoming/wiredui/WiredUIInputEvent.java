package polaris.messages.incoming.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.incoming.MessageHandler;

/**
 * Wired UI input (AIR 1372): {@code int furniId, int requestId, string inputName, string value}. Dialog and cutscene
 * inputs are answered with 3271; keyboard inputs never are and have their own limit, so no packet limit here.
 */
public class WiredUIInputEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int furniId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        int requestId = this.packet.readInt();
        String inputName = this.packet.readString();
        String value = this.packet.readString();
        WiredUISupport.handleInput(this.currentRoom(), this.client.getUser(), furniId, requestId, inputName, value);
    }
}
