package polaris.messages.incoming.users;

import polaris.Emulator;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserStats;
import polaris.hotel.users.infostand.InfostandBackgroundManager;
import polaris.hotel.users.infostand.InfostandBackgroundManager.Category;
import polaris.hotel.users.profile.ProfileAvatarPose;
import polaris.hotel.users.profile.ProfileImageService;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.users.RoomUserDataComposer;

public class ChangeInfostandBgEvent extends MessageHandler {
    private static final String COOLDOWN_KEY = "infostand_bg_cooldown";
    private static final long COOLDOWN_MS = 500L;
    private static final int MIN_ID = 0;
    private static final int MAX_ID = 9999;
    private static final int KEEP = -1;
    /** An accent of the player's own colour: this bit over the colour as 0xRRGGBB. */
    public static final int CUSTOM_ACCENT = 0x1000000;

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        UserInfo info = user.getUserInfo();
        if (info == null) return;

        UserStats stats = user.getUserStats();
        if (stats != null) {
            long now = System.currentTimeMillis();
            Object last = stats.cache.get(COOLDOWN_KEY);
            if (last instanceof Long lastChange && (now - lastChange) < COOLDOWN_MS) {
                return;
            }
            stats.cache.put(COOLDOWN_KEY, now);
        }

        int requestedBg = sanitize(this.packet.readInt());
        int requestedStand = sanitize(this.packet.readInt());
        int requestedOverlay = sanitize(this.packet.readInt());
        int requestedCard = this.packet.bytesAvailable() >= 4 ? sanitize(this.packet.readInt()) : 0;
        int requestedBorder = this.packet.bytesAvailable() >= 4 ? sanitize(this.packet.readInt()) : 0;
        // Profile banner and accent: a client that leaves them out, or sends KEEP, keeps the saved ones.
        int requestedBanner = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : KEEP;
        int requestedAccent = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : KEEP;
        // The avatar's pose in the picture, one block: a client that leaves it out, or sends KEEP as the direction,
        // keeps the saved pose. A direction outside 0-7 keeps the saved one, offsets are clamped to the box.
        int requestedDirection = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : ProfileAvatarPose.KEEP;
        int requestedOffsetX = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : 0;
        int requestedOffsetY = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : 0;
        ProfileAvatarPose pose = ProfileAvatarPose.resolve(
                requestedDirection, requestedOffsetX, requestedOffsetY, info.getProfileAvatarPose());
        // A feature the hotel turned off keeps whatever was saved, for the day it is turned on again.
        ProfileImageService.Settings settings = ProfileImageService.get().settings();
        requestedBanner =
                requestedBanner == KEEP || !settings.banner() ? info.getProfileBanner() : sanitize(requestedBanner);
        int rawAccent = requestedAccent;
        boolean customAccent = settings.theme() && isCustomAccent(rawAccent);
        requestedAccent =
                requestedAccent == KEEP || !settings.theme() ? info.getProfileAccent() : sanitize(requestedAccent);

        InfostandBackgroundManager manager = Emulator.getGameEnvironment() != null
                ? Emulator.getGameEnvironment().getInfostandBackgroundManager()
                : null;

        int backgroundImage = resolve(manager, user, Category.BACKGROUND, requestedBg, info.getInfostandBg());
        int backgroundStand = resolve(manager, user, Category.STAND, requestedStand, info.getInfostandStand());
        int backgroundOverlay = resolve(manager, user, Category.OVERLAY, requestedOverlay, info.getInfostandOverlay());
        int backgroundCard = resolve(manager, user, Category.CARD, requestedCard, info.getInfostandCardBg());
        int backgroundBorder = resolve(manager, user, Category.BORDER, requestedBorder, info.getInfostandBorder());
        int profileBanner = resolve(manager, user, Category.BANNER, requestedBanner, info.getProfileBanner());
        int profileAccent = customAccent
                ? rawAccent
                : resolve(manager, user, Category.ACCENT, requestedAccent, info.getProfileAccent());

        if (info.getInfostandBg() == backgroundImage
                && info.getInfostandStand() == backgroundStand
                && info.getInfostandOverlay() == backgroundOverlay
                && info.getInfostandCardBg() == backgroundCard
                && info.getInfostandBorder() == backgroundBorder
                && info.getProfileBanner() == profileBanner
                && info.getProfileAccent() == profileAccent
                && info.getProfileAvatarPose().equals(pose)) {
            return;
        }

        info.setInfostandBg(backgroundImage);
        info.setInfostandStand(backgroundStand);
        info.setInfostandOverlay(backgroundOverlay);
        info.setInfostandCardBg(backgroundCard);
        info.setInfostandBorder(backgroundBorder);
        info.setProfileBanner(profileBanner);
        info.setProfileAccent(profileAccent);
        info.setProfileAvatarPose(pose);
        info.run();

        if (info.getCurrentRoom() != null) {
            info.getCurrentRoom().sendComposer(new RoomUserDataComposer(user).compose());
        } else {
            this.client.sendResponse(new RoomUserDataComposer(user));
        }
    }

    /** The accent bit with nothing above it, so the colour is the low 24 bits. */
    static boolean isCustomAccent(int value) {
        return (value & 0xFF000000) == CUSTOM_ACCENT;
    }

    private static int sanitize(int value) {
        if (value < MIN_ID || value > MAX_ID) return 0;
        return value;
    }

    private static int resolve(
            InfostandBackgroundManager manager, User user, Category category, int requested, int current) {
        if (manager == null) return requested;
        return manager.canUse(user, category, requested) ? requested : current;
    }
}
