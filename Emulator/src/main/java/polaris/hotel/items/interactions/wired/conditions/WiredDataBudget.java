package polaris.hotel.items.interactions.wired.conditions;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * What a condition that remembers users may save: items.wired_data is varchar(10000). The "first time" and "once a
 * day" boxes remember up to 10,000 users in memory, but their JSON passed the column at about 1,250 and 600 users;
 * the update failed (or was cut off) and after a restart the later users got their reward again. The oldest users
 * are left out of what is saved until it fits.
 */
final class WiredDataBudget {
    static final int MAX_CHARS = 9_000;

    private WiredDataBudget() {}

    static <T> String fit(List<T> oldestFirst, Function<List<T>, String> toJson) {
        List<T> kept = oldestFirst;
        String json = toJson.apply(kept);

        while (json.length() > MAX_CHARS && !kept.isEmpty()) {
            long over = json.length() - MAX_CHARS;
            int drop = (int) Math.min(kept.size(), Math.max(1L, kept.size() * over / json.length() + 1));

            kept = new ArrayList<>(kept.subList(drop, kept.size()));
            json = toJson.apply(kept);
        }

        return json;
    }
}
