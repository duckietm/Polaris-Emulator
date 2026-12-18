package polaris.messages.outgoing.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Wired UI update result (AIR 3596): the answer to a configuration save, 0 when stored or an error code. */
public class WiredUIUpdateResultComposer extends MessageComposer {
    private final int furniId;
    private final int errorCode;

    public WiredUIUpdateResultComposer(int furniId, int errorCode) {
        this.furniId = furniId;
        this.errorCode = errorCode;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUIUpdateResultComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.furniId));
        this.response.appendInt(this.errorCode);
        return this.response;
    }
}
