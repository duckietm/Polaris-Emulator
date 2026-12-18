package polaris.messages.outgoing.wiredofficial;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Wired sample play (AIR 2303): {@code int roomId, int sampleId}. The client plays the trax sample on its WIRED volume
 * channel while it is in that room.
 */
public class WiredSamplePlayComposer extends MessageComposer {
    private final int roomId;
    private final int sampleId;

    public WiredSamplePlayComposer(int roomId, int sampleId) {
        this.roomId = roomId;
        this.sampleId = sampleId;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredSamplePlayComposer);
        this.response.appendInt(this.roomId);
        this.response.appendInt(this.sampleId);
        return this.response;
    }
}
