package polaris.hotel.earnings;

import java.util.Arrays;
import java.util.Optional;

public enum EarningsCategory {
    DAILY_GIFT("daily_gift"),
    GAMES("games"),
    ACHIEVEMENTS("achievements"),
    MARKETPLACE("marketplace"),
    HC_PAYDAY("hc_payday"),
    LEVEL_PROGRESS("level_progress"),
    DONATIONS("donations"),
    BONUS_BAG("bonus_bag"),
    MYSTERY_BOXES("mystery_boxes"),
    CLUB_JOB("club_job"),
    /** AIR earnings category 13 ("Agency"), filled by wired credits (see {@link WiredEarnings}). */
    AGENCY("agency"),
    /** AIR earnings category 12 ("Wired chests"): credits a full coin chest passed on to its owner. */
    WIRED_CHEST("wired_chest");

    private final String key;

    EarningsCategory(String key) {
        this.key = key;
    }

    public String getKey() {
        return key;
    }

    public static Optional<EarningsCategory> fromKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }

        String normalized = key.trim().toLowerCase();
        return Arrays.stream(values())
                .filter(category -> category.key.equals(normalized))
                .findFirst();
    }
}
