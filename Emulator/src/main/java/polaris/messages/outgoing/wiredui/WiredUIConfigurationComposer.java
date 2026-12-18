package polaris.messages.outgoing.wiredui;

import polaris.hotel.wiredui.WiredUIData;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Wired UI configuration (AIR 56, ours 9486): the stored window of a Wired UI furni, for its editor. */
public class WiredUIConfigurationComposer extends MessageComposer {
    private final WiredUIData data;
    private final int furniId;

    public WiredUIConfigurationComposer(WiredUIData data, int furniId) {
        this.data = data;
        this.furniId = furniId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUIConfigurationComposer);
        this.data.write(this.response, this.furniId);
        return this.response;
    }
}
