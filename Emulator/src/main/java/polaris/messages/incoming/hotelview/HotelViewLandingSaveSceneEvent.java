package polaris.messages.incoming.hotelview;

import polaris.Emulator;
import polaris.hotel.hotelview.HotelViewManager;
import polaris.hotel.hotelview.HotelViewScene;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;

public class HotelViewLandingSaveSceneEvent extends MessageHandler {
    private static final int MAX_URL_LENGTH = 512;

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() {
        User user = this.client.getUser();

        if (user == null || !user.hasPermission(Permission.ACC_HOTELVIEW_EDIT)) return;

        HotelViewManager manager = Emulator.getGameEnvironment().getHotelViewManager();

        HotelViewScene current = manager.getScene();
        String backgroundUrl = limited(this.packet.readString());
        String leftUrl = limited(this.packet.readString());
        String rightUrl = limited(this.packet.readString());
        String drapeUrl = limited(this.packet.readString());
        int leftX = this.packet.readInt();
        int leftY = this.packet.readInt();
        int rightX = this.packet.readInt();
        int rightY = this.packet.readInt();
        int drapeX = this.packet.readInt();
        int drapeY = this.packet.readInt();
        int hallOfFameX = this.packet.readInt();
        int hallOfFameY = this.packet.readInt();
        boolean hallOfFameEnabled = this.packet.readBoolean();
        String hallOfFameMode = this.packet.readString();
        int hallOfFameCurrencyType = this.packet.readInt();
        // A client from before an option sends no flag for it: the current choice is kept.
        boolean backgroundUnderToolbar =
                this.packet.bytesAvailable() > 0 ? this.packet.readBoolean() : current.backgroundUnderToolbar();
        boolean christmasEnabled =
                this.packet.bytesAvailable() > 0 ? this.packet.readBoolean() : current.christmasEnabled();

        manager.saveScene(new HotelViewScene(
                backgroundUrl,
                leftUrl,
                rightUrl,
                drapeUrl,
                leftX,
                leftY,
                rightX,
                rightY,
                drapeX,
                drapeY,
                hallOfFameX,
                hallOfFameY,
                hallOfFameEnabled,
                hallOfFameMode,
                hallOfFameCurrencyType,
                java.util.List.of(),
                backgroundUnderToolbar,
                christmasEnabled));
    }

    private static String limited(String value) {
        if (value == null) return "";

        String normalized = value.trim();
        return normalized.length() > MAX_URL_LENGTH ? normalized.substring(0, MAX_URL_LENGTH) : normalized;
    }
}
