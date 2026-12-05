package polaris.messages.incoming.camera;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The camera cooldown and the daily photo count, per user id and outside the session. Both lived in the session
 * cache, which every login empties: with a relog every 50 photos one account could write thousands of photos a day,
 * two PNG files each, and fill the server's disk. The room-thumbnail cooldown is kept here for the same reason, and a
 * user has at most one server render (photo or thumbnail) running at a time, so one player cannot hold every render
 * worker.
 */
final class CameraQuota {

    static final int DAY_SECONDS = 86_400;

    private record Day(int start, int count) {}

    private static final Cache<Integer, Integer> LAST_ATTEMPT = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterWrite(Duration.ofHours(1))
            .build();

    private static final Cache<Integer, Day> DAILY = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterWrite(Duration.ofSeconds(DAY_SECONDS + 3_600L))
            .build();

    private static final Cache<Integer, Integer> LAST_THUMBNAIL = Caffeine.newBuilder()
            .maximumSize(100_000)
            .expireAfterWrite(Duration.ofHours(1))
            .build();

    private static final Set<Integer> RENDERING = ConcurrentHashMap.newKeySet();

    private CameraQuota() {}

    /** The time of the user's last room-thumbnail attempt, or null. */
    static Integer lastThumbnail(int userId) {
        return LAST_THUMBNAIL.getIfPresent(userId);
    }

    static void markThumbnail(int userId, int now) {
        LAST_THUMBNAIL.put(userId, now);
    }

    /** Claims the user's one server render; false while another of theirs is queued or running. */
    static boolean startRender(int userId) {
        return RENDERING.add(userId);
    }

    /** Frees the user's server render, once it is done, failed or could not be queued. */
    static void finishRender(int userId) {
        RENDERING.remove(userId);
    }

    /** The time of the user's last photo attempt, or null. */
    static Integer lastAttempt(int userId) {
        return LAST_ATTEMPT.getIfPresent(userId);
    }

    static void markAttempt(int userId, int now) {
        LAST_ATTEMPT.put(userId, now);
    }

    /** Gives the cooldown back after a refusal that was the server's doing, not the upload's. */
    static void refundAttempt(int userId) {
        LAST_ATTEMPT.invalidate(userId);
    }

    /** Photos taken in the current 24 h window. */
    static int dailyCount(int userId, int now) {
        Day day = DAILY.getIfPresent(userId);

        return day == null || now - day.start() >= DAY_SECONDS ? 0 : day.count();
    }

    static void recordPhoto(int userId, int now) {
        DAILY.asMap()
                .compute(
                        userId,
                        (id, day) -> day == null || now - day.start() >= DAY_SECONDS
                                ? new Day(now, 1)
                                : new Day(day.start(), day.count() + 1));
    }

    /** Visible for tests. */
    static void reset() {
        LAST_ATTEMPT.invalidateAll();
        DAILY.invalidateAll();
        LAST_THUMBNAIL.invalidateAll();
        RENDERING.clear();
    }
}
