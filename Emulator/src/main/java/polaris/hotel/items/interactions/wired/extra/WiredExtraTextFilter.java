package polaris.hotel.items.interactions.wired.extra;

import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.permissions.Permission;
import polaris.hotel.users.User;

/**
 * The word filter for text an add-on keeps and a message or the room shows later: placeholder values, text connector
 * mappings, leaderboard titles and labels. Those texts reach the room through boxes whose own text was filtered at
 * save, as {@code $(name)} or a variable, so they passed the filter unseen. A builder with {@code ACC_SUPERWIRED}
 * writes them unfiltered, as with the message boxes.
 */
final class WiredExtraTextFilter {
    private WiredExtraTextFilter() {}

    static String filter(String text, GameClient author) {
        if (text == null || text.isEmpty()) return text == null ? "" : text;

        User user = (author == null) ? null : author.getUser();
        if (user != null && user.hasPermission(Permission.ACC_SUPERWIRED)) return text;

        GameEnvironment environment = WiredPlatform.gameEnvironment();
        if (environment == null || environment.getWordFilter() == null) return text;

        // No user: a filtered word in a box's text must not mute the builder who saved it (as with show-message).
        return environment.getWordFilter().filter(text, null);
    }
}
