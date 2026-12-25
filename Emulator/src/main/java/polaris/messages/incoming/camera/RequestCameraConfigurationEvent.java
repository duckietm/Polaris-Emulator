package polaris.messages.incoming.camera;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.camera.CameraPriceComposer;

/** Sends the prices the purchase and publish handlers charge, with the currency of each. */
public class RequestCameraConfigurationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        this.client.sendResponse(new CameraPriceComposer(
                CameraPurchaseEvent.CAMERA_PURCHASE_CREDITS,
                CameraPurchaseEvent.CAMERA_PURCHASE_POINTS,
                CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS,
                CameraPurchaseEvent.CAMERA_PURCHASE_POINTS_TYPE,
                CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE));
    }
}
