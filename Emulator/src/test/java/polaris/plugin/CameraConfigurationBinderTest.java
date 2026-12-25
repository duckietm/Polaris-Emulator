package polaris.plugin;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import polaris.core.ConfigurationManager;
import polaris.messages.incoming.camera.CameraPublishToWebEvent;
import polaris.messages.incoming.camera.CameraPurchaseEvent;
import polaris.messages.incoming.camera.CameraRoomPictureEvent;
import polaris.messages.incoming.camera.CameraRoomThumbnailEvent;

/** The checkout showed the settings while the handlers charged fixed amounts. */
class CameraConfigurationBinderTest {
    private int[] original;

    @TempDir
    Path directory;

    @BeforeEach
    void remember() {
        this.original = values();
    }

    @AfterEach
    void restore() {
        apply(this.original);
    }

    @Test
    void theHandlersChargeWhatTheSettingsSay() throws Exception {
        this.bind("camera.price.credits=3\ncamera.price.points=4\ncamera.price.points.type=0\n"
                + "camera.price.points.publish=10\ncamera.price.points.publish.type=0\n"
                + "camera.publish.delay=60\ncamera.render.delay=5\n");

        assertValues(3, 4, 0, 10, 0, 60, 5, 5);
    }

    @Test
    void aMissingOrNegativeSettingKeepsTheOldValue() throws Exception {
        apply(new int[] {2, 0, 5, 1, 5, 180, 15, 15});
        this.bind("camera.price.credits=-1\n");

        assertValues(2, 0, 5, 1, 5, 180, 15, 15);
    }

    private void bind(String settings) throws Exception {
        Path file = this.directory.resolve("config.ini");
        Files.writeString(file, settings);
        new CameraConfigurationBinder(new ConfigurationManager(file.toString())).bind();
    }

    private static void assertValues(int... expected) {
        int[] actual = values();
        for (int index = 0; index < expected.length; index++) {
            assertEquals(expected[index], actual[index], "value " + index);
        }
    }

    private static int[] values() {
        return new int[] {
            CameraPurchaseEvent.CAMERA_PURCHASE_CREDITS,
            CameraPurchaseEvent.CAMERA_PURCHASE_POINTS,
            CameraPurchaseEvent.CAMERA_PURCHASE_POINTS_TYPE,
            CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS,
            CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE,
            CameraPublishToWebEvent.CAMERA_PUBLISH_DELAY,
            CameraRoomPictureEvent.CAMERA_RENDER_DELAY,
            CameraRoomThumbnailEvent.CAMERA_RENDER_DELAY
        };
    }

    private static void apply(int[] values) {
        CameraPurchaseEvent.CAMERA_PURCHASE_CREDITS = values[0];
        CameraPurchaseEvent.CAMERA_PURCHASE_POINTS = values[1];
        CameraPurchaseEvent.CAMERA_PURCHASE_POINTS_TYPE = values[2];
        CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS = values[3];
        CameraPublishToWebEvent.CAMERA_PUBLISH_POINTS_TYPE = values[4];
        CameraPublishToWebEvent.CAMERA_PUBLISH_DELAY = values[5];
        CameraRoomPictureEvent.CAMERA_RENDER_DELAY = values[6];
        CameraRoomThumbnailEvent.CAMERA_RENDER_DELAY = values[7];
    }
}
