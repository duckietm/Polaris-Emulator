package polaris.messages.incoming.camera;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufInputStream;
import io.netty.buffer.ByteBufUtil;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.imaging.camera.CameraPhotoFiles;
import polaris.imaging.camera.CameraRenderException;
import polaris.imaging.camera.CameraRenderMode;
import polaris.imaging.camera.CameraRenderRuntime;
import polaris.imaging.camera.CameraRenderService;
import polaris.imaging.camera.CameraRenderSettings;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.camera.CameraRoomThumbnailSavedComposer;

/**
 * RenderRoomThumbnail (1982): the room owner's navigator thumbnail, either a PNG the client
 * rendered or the official client's scene JSON, rendered here at 110x110. {@code
 * camera.render.mode} applies as for photos.
 */
public class CameraRoomThumbnailEvent extends MessageHandler {
    private static final Logger LOGGER = LoggerFactory.getLogger(CameraRoomThumbnailEvent.class);

    public static int CAMERA_RENDER_DELAY = 15;
    public static int MAX_THUMBNAIL_BYTES = 1024 * 1024; // 1 MB max for thumbnails
    public static int MAX_THUMBNAIL_WIDTH = 640;
    public static int MAX_THUMBNAIL_HEIGHT = 640;

    private ByteBuf image = null;

    @Override
    public void handle() {
        try {
            this.make();
        } finally {
            if (this.image != null) {
                this.image.release();
            }
        }
    }

    private void make() {
        User user = this.client.getUser();
        if (!user.hasPermission("acc_camera")) {
            refuse(this.client, user, text("camera.permission"));
            return;
        }

        int timestamp = Emulator.getIntUnixTimestamp();
        UserInfo userInfo = user.getUserInfo();
        Room room = userInfo.getCurrentRoom();
        if (room == null || !room.isOwner(user)) {
            this.client.sendResponse(new CameraRoomThumbnailSavedComposer(false, false));
            return;
        }

        // The cooldown belongs to the user, not the session: a relog used to clear it.
        Integer lastThumbnail = CameraQuota.lastThumbnail(userInfo.getId());
        if (lastThumbnail != null && timestamp - lastThumbnail < CAMERA_RENDER_DELAY) {
            String alertMessage = text("camera.wait")
                    .replace("%seconds%", Integer.toString(CAMERA_RENDER_DELAY - (timestamp - lastThumbnail)));
            refuse(this.client, user, alertMessage);
            return;
        }

        CameraQuota.markThumbnail(userInfo.getId(), timestamp);

        int count = this.packet.readInt();

        // Reject oversized payloads before reading
        if (count <= 0
                || count > MAX_THUMBNAIL_BYTES
                || count > this.packet.getBuffer().readableBytes()) {
            LOGGER.warn(
                    "User {} attempted thumbnail upload with invalid size: {} bytes", userInfo.getUsername(), count);
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        this.image = this.packet.getBuffer().readBytes(count);

        CameraRenderService service = CameraRenderRuntime.service();
        ConfigurationManager config = Emulator.getConfig();
        CameraRenderMode mode = service != null
                ? service.settings().mode()
                : CameraRenderMode.parse(config == null ? null : config.getValue(CameraRenderSettings.MODE, "auto"));
        CameraRenderMode.Payload payload =
                CameraRenderMode.Payload.detect(ByteBufUtil.getBytes(this.image, 0, Math.min(4, count), true));
        CameraRenderMode.Decision decision =
                mode.decide(payload, service != null && service.isServerRenderingAvailable());

        switch (decision) {
            case STORE_UPLOAD -> this.storeUpload(user, userInfo, room, config);
            case RENDER -> this.submitServerRender(service, user, userInfo, room);
            default -> {
                CameraRoomPictureEvent.logRefusal(decision, userInfo.getUsername(), mode, "thumbnail");
                refuse(this.client, user, text("camera.error.creation"));
            }
        }
    }

    private void submitServerRender(CameraRenderService service, User user, UserInfo userInfo, Room room) {
        CameraRenderSettings settings = service.settings();
        if (this.image.readableBytes() > settings.maxCompressedBytes()) {
            LOGGER.warn(
                    "Camera thumbnail from {} refused: scene is {} bytes compressed, limit {}.",
                    userInfo.getUsername(),
                    this.image.readableBytes(),
                    settings.maxCompressedBytes());
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }
        // One server render per user at a time, shared with photos.
        int userId = userInfo.getId();
        if (!CameraQuota.startRender(userId)) {
            refuse(
                    this.client,
                    user,
                    CameraRoomPictureEvent.text(
                            "camera.render.busy", "The camera is busy right now. Please try again in a moment."));
            return;
        }
        int roomId = room.getId();
        String failure = text("camera.error.creation");
        GameClient gameClient = this.client;
        CameraRenderService.Job job = new CameraRenderService.Job(
                CameraRenderService.Kind.THUMBNAIL,
                ByteBufUtil.getBytes(this.image),
                roomId,
                room.getBackgroundTonerColor().getRGB(),
                room.getWallPaint(),
                rendered -> {
                    try {
                        CameraPhotoFiles.writeThumbnail(
                                rendered, service.settings().thumbnailOutputDir(), roomId);
                        gameClient.sendResponse(new CameraRoomThumbnailSavedComposer());
                    } catch (CameraRenderException e) {
                        LOGGER.error("Thumbnail for room {} not saved: {}", roomId, e.getMessage());
                        refuse(gameClient, user, failure);
                    } finally {
                        CameraQuota.finishRender(userId);
                    }
                },
                error -> {
                    CameraQuota.finishRender(userId);
                    LOGGER.warn(
                            "Thumbnail for room {} by {} not rendered: {} ({})",
                            roomId,
                            userInfo.getUsername(),
                            error.getMessage(),
                            error.reason());
                    refuse(gameClient, user, failure);
                });
        if (!service.submit(job)) {
            CameraQuota.finishRender(userId);
            LOGGER.warn("Camera thumbnail for {} refused: the render queue is full.", userInfo.getUsername());
            refuse(
                    this.client,
                    user,
                    CameraRoomPictureEvent.text(
                            "camera.render.busy", "The camera is busy right now. Please try again in a moment."));
        }
    }

    private void storeUpload(User user, UserInfo userInfo, Room room, ConfigurationManager config) {
        // Validate dimensions before fully decoding (prevents decompression bombs)
        int[] dimensions;
        try {
            dimensions = readPNGDimensions(this.image);
        } catch (IOException _) {
            LOGGER.warn("User {} uploaded thumbnail with unreadable dimensions", userInfo.getUsername());
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        if (dimensions == null
                || dimensions[0] <= 0
                || dimensions[1] <= 0
                || dimensions[0] > MAX_THUMBNAIL_WIDTH
                || dimensions[1] > MAX_THUMBNAIL_HEIGHT) {
            LOGGER.warn(
                    "User {} attempted thumbnail upload with invalid dimensions: {}x{}",
                    userInfo.getUsername(),
                    dimensions != null ? dimensions[0] : "null",
                    dimensions != null ? dimensions[1] : "null");
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        BufferedImage theImage;
        try (ByteBufInputStream in = new ByteBufInputStream(this.image)) {
            theImage = ImageIO.read(in);
        } catch (IOException e) {
            LOGGER.error("Failed to decode thumbnail from user {}", userInfo.getUsername(), e);
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        if (theImage == null) {
            LOGGER.warn("User {} uploaded thumbnail that could not be decoded", userInfo.getUsername());
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        // Double-check decoded dimensions
        if (theImage.getWidth() > MAX_THUMBNAIL_WIDTH || theImage.getHeight() > MAX_THUMBNAIL_HEIGHT) {
            LOGGER.warn(
                    "User {} decoded thumbnail exceeds dimension limits: {}x{}",
                    userInfo.getUsername(),
                    theImage.getWidth(),
                    theImage.getHeight());
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        File imageFile = new File(config.getValue("imager.location.output.thumbnail") + room.getId() + ".png");
        try {
            ImageIO.write(theImage, "png", imageFile);
        } catch (IOException e) {
            LOGGER.error("Failed to write thumbnail for room {}", room.getId(), e);
            refuse(this.client, user, text("camera.error.creation"));
            return;
        }

        this.client.sendResponse(new CameraRoomThumbnailSavedComposer());
    }

    /** Tells the owner why, and the thumbnail camera that it can be used again. */
    private static void refuse(GameClient client, User user, String reason) {
        user.alert(reason);
        client.sendResponse(new CameraRoomThumbnailSavedComposer(false, false));
    }

    private static String text(String key) {
        return CameraRoomPictureEvent.text(key, null);
    }

    /**
     * Read PNG dimensions from the IHDR chunk without fully decoding the image.
     * This prevents decompression bomb attacks by checking dimensions before allocation.
     */
    private int[] readPNGDimensions(ByteBuf buf) throws IOException {
        try (ByteBufInputStream in = new ByteBufInputStream(buf.duplicate())) {
            try (ImageInputStream iis = ImageIO.createImageInputStream(in)) {
                Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
                if (!readers.hasNext()) return null;

                ImageReader reader = readers.next();
                try {
                    reader.setInput(iis);
                    int width = reader.getWidth(0);
                    int height = reader.getHeight(0);
                    return new int[] {width, height};
                } finally {
                    reader.dispose();
                }
            }
        }
    }
}
