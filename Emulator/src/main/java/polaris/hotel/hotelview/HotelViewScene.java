package polaris.hotel.hotelview;

public record HotelViewScene(
        String backgroundUrl,
        String leftUrl,
        String rightUrl,
        String drapeUrl,
        int leftX,
        int leftY,
        int rightX,
        int rightY,
        int drapeX,
        int drapeY,
        int hallOfFameX,
        int hallOfFameY,
        boolean hallOfFameEnabled,
        String hallOfFameMode,
        int hallOfFameCurrencyType,
        java.util.List<HotelViewHallOfFameUser> hallOfFameUsers,
        // false: the view ends on top of the toolbar instead of running on behind it.
        boolean backgroundUnderToolbar,
        // true: the client draws its Christmas decoration (snow, lights) over the landing view.
        boolean christmasEnabled) {
    public static final HotelViewScene EMPTY = new HotelViewScene(
            "",
            "",
            "",
            "",
            -1,
            -1,
            -1,
            -1,
            -1,
            -1,
            -1,
            -1,
            false,
            "latest_registered",
            0,
            java.util.List.of(),
            true,
            false);

    /** The scene as it was before the Christmas option, kept for callers built against it: the decoration stays off. */
    public HotelViewScene(
            String backgroundUrl,
            String leftUrl,
            String rightUrl,
            String drapeUrl,
            int leftX,
            int leftY,
            int rightX,
            int rightY,
            int drapeX,
            int drapeY,
            int hallOfFameX,
            int hallOfFameY,
            boolean hallOfFameEnabled,
            String hallOfFameMode,
            int hallOfFameCurrencyType,
            java.util.List<HotelViewHallOfFameUser> hallOfFameUsers,
            boolean backgroundUnderToolbar) {
        this(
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
                hallOfFameUsers,
                backgroundUnderToolbar,
                false);
    }
}
