package polaris.messages.outgoing.wiredui;

import polaris.hotel.wiredui.WiredUIData;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Wired UI show (AIR 1271): wf_act_open_ui shows a Wired UI furni's window to the player. */
public class WiredUIShowComposer extends MessageComposer {
    private final WiredUIData data;
    private final int furniId;

    public WiredUIShowComposer(WiredUIData data, int furniId) {
        this.data = data;
        this.furniId = furniId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredUIShowComposer);
        this.data.write(this.response, this.furniId);
        return this.response;
    }
}
