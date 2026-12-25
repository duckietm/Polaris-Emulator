package polaris.plugin;

import polaris.core.ConfigurationManager;
import polaris.core.config.ConfigurationBinder;
import polaris.messages.incoming.camera.CameraPublishToWebEvent;
import polaris.messages.incoming.camera.CameraPurchaseEvent;
import polaris.messages.incoming.camera.CameraRoomPictureEvent;
import polaris.messages.incoming.camera.CameraRoomThumbnailEvent;

/**
 * Applies the {@code camera.price.*} and delay settings to the camera handlers, so what a player pays is what the
 * checkout shows. A setting that is missing or negative keeps the handler's own value.
 */
final class CameraConfigurationBinder extends ConfigurationBinder {

    CameraConfigurationBinder(ConfigurationManager configuration) {
        super(configuration);
    }

    void bind() {
        this.apply(
                "camera.price.credits",
                () -> CameraPurchaseEvent.CAMERA_PURCHASE_CREDITS =
                        this.amount("camera.price.credits", CameraPurchaseEvent.CAMERA_PURCHASE_CREDITS));
        this.apply(
                "camera.price.points",
                () -> CameraPurchaseEvent.CAMERA_PURCHASE_POINTS =
                        this.amount("camera.price.points", CameraPurchaseEvent.CAMERA_PURCHASE_POINTS));
        this.apply(
                "camera.price.points.type",
                () -> CameraPurchaseEvent.CAMERA_PURCHASE_POINTS_TYPE =
                        this.amount("camera.price.points.type", CameraPurchaseEvent.CAMERA_PURCHASE_POINTS_TYPE));
        this.apply(
                "camera.price.points.publish",
                () -> CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS =
                        this.amount("camera.price.points.publish", CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS));
        this.apply(
                "camera.price.points.publish.type",
                () -> CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE = this.amount(
                        "camera.price.points.publish.type", CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE));
        this.apply(
                "camera.publish.delay",
                () -> CameraPublishToWebEvent.CAMERA_PUBLISH_DELAY =
                        this.amount("camera.publish.delay", CameraPublishToWebEvent.CAMERA_PUBLISH_DELAY));
        this.apply("camera.render.delay", () -> {
            CameraRoomPictureEvent.CAMERA_RENDER_DELAY =
                    this.amount("camera.render.delay", CameraRoomPictureEvent.CAMERA_RENDER_DELAY);
            CameraRoomThumbnailEvent.CAMERA_RENDER_DELAY = CameraRoomPictureEvent.CAMERA_RENDER_DELAY;
        });
    }

    private int amount(String key, int current) {
        int value = this.configuration.getInt(key, current);
        return value < 0 ? current : value;
    }
}
