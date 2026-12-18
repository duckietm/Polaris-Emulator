package polaris.messages.outgoing.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Wired UI open configuration (AIR 2991): a player who may edit wired used a Wired UI furni; the client opens the
 * configuration window and asks for the stored window with 9487.
 */
public class WiredUIOpenConfigurationComposer extends MessageComposer {
    private final int furniId;

    public WiredUIOpenConfigurationComposer(int furniId) {
        this.furniId = furniId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUIOpenConfigurationComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.furniId));
        return this.response;
    }
}
