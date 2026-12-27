package polaris.hotel.achievements.resolution;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * What a resolution statue shows, in the official client's terms: the state that picks the window of a click, the badge
 * (drawn on an achieved statue only), the owner and the date of its engraving. {@code endsAt} is ours: it lets a statue
 * nobody looked at turn into a failed one by itself.
 */
public record ResolutionStatueData(int state, String badgeCode, String ownerName, String date, int endsAt) {
    public static final int NOT_STARTED = 0;
    public static final int IN_PROGRESS = 1;
    public static final int ACHIEVED = 2;
    public static final int FAILED = 3;

    /** The badge code the official client reads as "no badge". */
    private static final String NO_BADGE = "ACH_0";

    private static final String SEPARATOR = "\t";
    private static final int PARTS = 5;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d-M-yyyy");

    public static final ResolutionStatueData NONE = new ResolutionStatueData(NOT_STARTED, NO_BADGE, "", "", 0);

    public static ResolutionStatueData of(AchievementResolution resolution, String ownerName, int now) {
        if (resolution == null) return NONE;

        int state = IN_PROGRESS;
        int date = resolution.startedAt();
        if (resolution.completed()) {
            state = ACHIEVED;
            date = resolution.completedAt();
        } else if (resolution.expired(now)) {
            state = FAILED;
        }
        return new ResolutionStatueData(
                state,
                resolution.badgeCode(),
                ownerName == null ? "" : ownerName,
                DATE.format(Instant.ofEpochSecond(date).atZone(ZoneId.systemDefault())),
                resolution.endsAt());
    }

    /** Reads a statue's stored data; anything else (the plain state of a statue from before) is a statue without promise. */
    public static ResolutionStatueData parse(String extradata) {
        String[] parts = extradata == null ? new String[0] : extradata.split(SEPARATOR, -1);
        if (parts.length != PARTS) return NONE;

        try {
            return new ResolutionStatueData(
                    Integer.parseInt(parts[0]), parts[1], parts[2], parts[3], Integer.parseInt(parts[4]));
        } catch (NumberFormatException _) {
            return NONE;
        }
    }

    public String serialize() {
        return String.join(
                SEPARATOR,
                String.valueOf(this.state),
                this.badgeCode,
                this.ownerName,
                this.date,
                String.valueOf(this.endsAt));
    }

    /** This data at a later moment: a promise whose clock ran out has failed. The same object when nothing changes. */
    public ResolutionStatueData at(int now) {
        if (this.state != IN_PROGRESS || this.endsAt <= 0 || now < this.endsAt) return this;

        return new ResolutionStatueData(FAILED, this.badgeCode, this.ownerName, this.date, this.endsAt);
    }
}
