package polaris.hotel.guides;

import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.database.SqlQueries;
import polaris.threading.ThreadPooling;

/**
 * The guide tour history (table guide_tours): one row per finished tour, with the newcomer's recommendation. Rows
 * are only added. Writes run off the calling thread.
 */
public final class GuideTourLog {
    private static final Logger LOGGER = LoggerFactory.getLogger(GuideTourLog.class);

    static final int MAX_REQUEST = 255;
    static final String INSERT = "INSERT INTO guide_tours"
            + " (helper_id, noob_id, help_request, recommended, started_at, ended_at, messages)"
            + " VALUES (?, ?, ?, ?, ?, ?, ?)";

    record Entry(
            int helperId,
            int noobId,
            String helpRequest,
            String recommended,
            int startedAt,
            int endedAt,
            int messages) {}

    private GuideTourLog() {}

    /** Writes the finished tour; nothing when the database is not there (tests, early shutdown). */
    static void save(GuideTour tour) {
        if (WiredPlatform.database() == null) {
            return;
        }

        Entry entry = entryOf(tour);
        Runnable task = () -> {
            try {
                SqlQueries.update(
                        INSERT,
                        entry.helperId(),
                        entry.noobId(),
                        entry.helpRequest(),
                        entry.recommended(),
                        entry.startedAt(),
                        entry.endedAt(),
                        entry.messages());
            } catch (SqlQueries.DataAccessException e) {
                LOGGER.error("Failed to write the guide tour of user {}", entry.noobId(), e);
            }
        };

        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) {
            threading.run(task);
        } else {
            task.run();
        }
    }

    static Entry entryOf(GuideTour tour) {
        String request = tour.getHelpRequest() == null ? "" : tour.getHelpRequest();

        return new Entry(
                tour.getHelper() == null ? 0 : tour.getHelper().getUserInfo().getId(),
                tour.getNoob().getUserInfo().getId(),
                request.length() <= MAX_REQUEST ? request : request.substring(0, MAX_REQUEST),
                tour.getWouldRecommend().name().toLowerCase(Locale.ROOT),
                tour.getStartTime(),
                tour.getEndTime(),
                tour.messageCount());
    }
}
