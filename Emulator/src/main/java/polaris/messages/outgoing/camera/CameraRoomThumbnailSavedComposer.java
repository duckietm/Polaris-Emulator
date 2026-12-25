package polaris.messages.outgoing.camera;

import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

public class CameraRoomThumbnailSavedComposer extends MessageComposer {
    private final boolean ok;
    private final boolean renderLimitHit;

    public CameraRoomThumbnailSavedComposer() {
        this(true, false);
    }

    public CameraRoomThumbnailSavedComposer(boolean ok, boolean renderLimitHit) {
        this.ok = ok;
        this.renderLimitHit = renderLimitHit;
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.CameraRoomThumbnailSavedComposer);
        this.response.appendBoolean(this.ok);
        this.response.appendBoolean(this.renderLimitHit);
        return this.response;
    }

    public boolean isOk() {
        return this.ok;
    }

    public boolean isRenderLimitHit() {
        return this.renderLimitHit;
    }
}
