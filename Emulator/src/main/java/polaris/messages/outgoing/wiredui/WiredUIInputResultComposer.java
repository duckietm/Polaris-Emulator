package polaris.messages.outgoing.wiredui;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Wired UI input result (AIR 3271): the answer to a window input, echoing its request id, name and value; result 0
 * when accepted, 1 when the window was not open or has no such input.
 */
public class WiredUIInputResultComposer extends MessageComposer {
    private final int furniId;
    private final int requestId;
    private final String inputName;
    private final int result;
    private final String value;

    public WiredUIInputResultComposer(int furniId, int requestId, String inputName, int result, String value) {
        this.furniId = furniId;
        this.requestId = requestId;
        this.inputName = inputName;
        this.result = result;
        this.value = value;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUIInputResultComposer);
        this.response.appendInt(BuildersClubItemIds.toWire(this.furniId));
        this.response.appendInt(this.requestId);
        this.response.appendString(this.inputName);
        this.response.appendInt(this.result);
        this.response.appendString(this.value);
        return this.response;
    }
}
