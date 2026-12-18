package polaris.messages.outgoing.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Wired UI close (AIR 1873): the client hides the player's window of that furni. */
public class WiredUICloseComposer extends MessageComposer {
    private final int furniId;

    public WiredUICloseComposer(int furniId) {
        this.furniId = furniId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUICloseComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.furniId));
        return this.response;
    }
}
