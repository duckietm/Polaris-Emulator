package polaris.hotel;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.generic.alerts.HotelClosedAndOpensComposer;
import polaris.messages.outgoing.generic.alerts.HotelClosesAndWillOpenAtComposer;
import polaris.util.HotelDateTimeUtil;

public final class MaintenanceMode {
    public static final String KEY_ENABLED = "hotel.maintenance.enabled";
    public static final String KEY_MESSAGE = "hotel.maintenance.message";
    public static final String KEY_MIN_RANK = "hotel.maintenance.min_rank";
    /** Unix time maintenance was last switched on; the reopening time counts from it. */
    public static final String KEY_SINCE = "hotel.maintenance.since";
    /** How long a maintenance is expected to take, for the time the client says the hotel reopens. */
    public static final String KEY_EXPECTED_MINUTES = "hotel.maintenance.expected_minutes";

    public static final String DEFAULT_MESSAGE =
            "The hotel is currently undergoing maintenance. Please try again later.";
    public static final int DEFAULT_MIN_RANK = 5;
    public static final int DEFAULT_EXPECTED_MINUTES = 15;

    public static final int MAX_MESSAGE_LENGTH = 200;

    private MaintenanceMode() {}

    private static ConfigurationManager config() {
        return Emulator.getConfig();
    }

    public static boolean isEnabled() {
        return config().getBoolean(KEY_ENABLED, false);
    }

    public static String getMessage() {
        String message = config().getValue(KEY_MESSAGE, DEFAULT_MESSAGE);
        return (message == null || message.isBlank()) ? DEFAULT_MESSAGE : message;
    }

    /** Whether the hotel set a message of its own, which then is shown instead of the closed dialog. */
    public static boolean hasCustomMessage() {
        return !DEFAULT_MESSAGE.equals(getMessage());
    }

    public static int getMinRank() {
        return config().getInt(KEY_MIN_RANK, DEFAULT_MIN_RANK);
    }

    public static boolean canLogin(int rankId) {
        return !isEnabled() || rankId >= getMinRank();
    }

    /** Hotel time the closed hotel is expected to open again. */
    public static LocalTime reopensAt() {
        return reopensAt(
                config().getInt(KEY_SINCE, 0),
                config().getInt(KEY_EXPECTED_MINUTES, DEFAULT_EXPECTED_MINUTES),
                System.currentTimeMillis() / 1000L,
                HotelDateTimeUtil.getZoneId());
    }

    /**
     * The expected minutes after maintenance began or, once that has passed (or the start is
     * unknown), the next minute: the client then tells a user to try again shortly.
     */
    static LocalTime reopensAt(long since, int expectedMinutes, long now, ZoneId zone) {
        long expected = since > 0 ? since + Math.max(0, expectedMinutes) * 60L : 0;
        long at = expected > now ? expected : now + 60;
        return LocalTime.ofInstant(Instant.ofEpochSecond(at), zone);
    }

    /** InfoHotelClosed: to a user sent home ({@code thrownOut}) or staff who stay online. */
    public static ServerMessage closedNotice(boolean thrownOut) {
        LocalTime at = reopensAt();
        return new HotelClosesAndWillOpenAtComposer(at.getHour(), at.getMinute(), thrownOut).compose();
    }

    /** LoginFailedHotelClosed: to a login refused while the hotel is closed. */
    public static ServerMessage loginRefusedNotice() {
        LocalTime at = reopensAt();
        return new HotelClosedAndOpensComposer(at.getHour(), at.getMinute()).compose();
    }

    public static synchronized void setEnabled(boolean enabled, String message) {
        ConfigurationManager config = config();
        config.register(KEY_ENABLED, "0");
        config.register(KEY_MESSAGE, DEFAULT_MESSAGE);
        config.register(KEY_MIN_RANK, Integer.toString(DEFAULT_MIN_RANK));
        config.register(KEY_SINCE, "0");
        config.register(KEY_EXPECTED_MINUTES, Integer.toString(DEFAULT_EXPECTED_MINUTES));

        if (enabled && !isEnabled()) {
            config.update(KEY_SINCE, Long.toString(System.currentTimeMillis() / 1000L));
        }

        config.update(KEY_ENABLED, enabled ? "1" : "0");

        if (message != null && !message.isBlank()) {
            String trimmed = message.trim();
            if (trimmed.length() > MAX_MESSAGE_LENGTH) trimmed = trimmed.substring(0, MAX_MESSAGE_LENGTH);
            config.update(KEY_MESSAGE, trimmed);
        }

        config.saveToDatabase();
    }
}
