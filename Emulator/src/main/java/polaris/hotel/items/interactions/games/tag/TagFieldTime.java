package polaris.hotel.items.interactions.games.tag;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Seconds a player spent on a skating rink, counted in whole minutes across tiles.
 *
 * <p>Every rink tile is its own item, so a walk from one tile to the next used to throw away the
 * seconds spent on the first: a player skating for an hour across tiles earned nothing. The seconds
 * left over after the whole minutes are kept per player and per achievement and carried to the next tile.
 */
public final class TagFieldTime {
    /** No player keeps more than one minute's worth of seconds, so the map stays as small as the skaters. */
    private final Map<Integer, Integer> leftoverSeconds = new ConcurrentHashMap<>();

    /** Adds the seconds of one stay and answers the whole minutes they complete. */
    public int addSeconds(int userId, int seconds) {
        if (seconds <= 0) return 0;

        int total = this.leftoverSeconds.getOrDefault(userId, 0) + seconds;
        int minutes = total / 60;
        int rest = total % 60;

        if (rest == 0) {
            this.leftoverSeconds.remove(userId);
        } else {
            this.leftoverSeconds.put(userId, rest);
        }

        return minutes;
    }
}
