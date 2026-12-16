package polaris.messages.incoming.modtool;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.apache.commons.math3.util.Pair;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;

/**
 * The user classification of the moderation tools (the client's ":anew", ":uc" and ":uc hotel"): who is staff,
 * an ambassador, a new account or a regular user. The answer is the client's user classification window.
 */
final class UserClassification {
    static final String STAFF = "staff";
    static final String AMBASSADOR = "ambassador";
    static final String NEW = "new";
    static final String REGULAR = "regular";

    /** An account this young (in seconds) counts as new. */
    static final int NEW_ACCOUNT_SECONDS = 7 * 24 * 60 * 60;

    /** The most users one answer lists: the hotel-wide question would otherwise list everyone online. */
    static final int MAX_ENTRIES = 500;

    private UserClassification() {}

    static String classOf(User user, int now) {
        if (user.hasPermission(Permission.ACC_SUPPORTTOOL)) return STAFF;
        if (user.hasPermission(Permission.ACC_AMBASSADOR)) return AMBASSADOR;

        int created = user.getUserInfo().getAccountCreated();

        return created > 0 && now - created < NEW_ACCOUNT_SECONDS ? NEW : REGULAR;
    }

    /** The users of the asked class ("" or "all": everyone), each with its class, at most {@link #MAX_ENTRIES}. */
    static List<Pair<Integer, Pair<String, String>>> classify(Collection<User> users, String wanted, int now) {
        String filter = wanted == null ? "" : wanted.trim().toLowerCase();
        boolean everyone = filter.isEmpty() || filter.equals("all");
        List<Pair<Integer, Pair<String, String>>> entries = new ArrayList<>();

        for (User user : users) {
            if (entries.size() >= MAX_ENTRIES) break;
            if (user == null || user.getUserInfo() == null) continue;

            String type = classOf(user, now);

            if (!everyone && !type.equals(filter)) continue;

            entries.add(new Pair<>(
                    user.getUserInfo().getId(), new Pair<>(user.getUserInfo().getUsername(), type)));
        }

        return entries;
    }

    static int now() {
        return (int) (System.currentTimeMillis() / 1000L);
    }
}
