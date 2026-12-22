package polaris.hotel.livecam;

import polaris.core.ConfigurationManager;

/**
 * The hotel's livecam settings. Off unless {@code hotel.livecam.enabled} is set.
 *
 * @param enabled whether tickets are issued and viewers admitted
 * @param rotateSeconds how long each room is shown (10..600, default 30)
 * @param maxViewers viewers at once over the whole hotel (1..2000, default 200)
 * @param maxViewersPerVisitor viewers at once from one address (1..20, default 3)
 * @param ticketTtlSeconds how long an issued ticket stays usable (10..300, default 60)
 * @param maxWatchMinutes how long one viewer may stay connected (1..1440, default 180)
 */
public record LivecamSettings(
        boolean enabled,
        int rotateSeconds,
        int maxViewers,
        int maxViewersPerVisitor,
        int ticketTtlSeconds,
        int maxWatchMinutes) {

    public static final LivecamSettings DEFAULTS = new LivecamSettings(false, 30, 200, 3, 60, 180);

    public static LivecamSettings from(ConfigurationManager config) {
        if (config == null) {
            return DEFAULTS;
        }
        return new LivecamSettings(
                config.getBoolean("hotel.livecam.enabled", false),
                Math.clamp(config.getInt("hotel.livecam.rotate.seconds", 30), 10, 600),
                Math.clamp(config.getInt("hotel.livecam.viewers.max", 200), 1, 2000),
                Math.clamp(config.getInt("hotel.livecam.viewers.per_ip", 3), 1, 20),
                Math.clamp(config.getInt("hotel.livecam.ticket.ttl.seconds", 60), 10, 300),
                Math.clamp(config.getInt("hotel.livecam.watch.max_minutes", 180), 1, 1440));
    }
}
