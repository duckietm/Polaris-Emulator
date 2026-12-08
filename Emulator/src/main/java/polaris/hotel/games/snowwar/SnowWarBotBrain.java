package polaris.hotel.games.snowwar;

/** What a bot of the cooperative mode does next. No state, no randomness. */
public final class SnowWarBotBrain {
    public enum Action {
        WAIT,
        MAKE_SNOWBALL,
        WALK,
        THROW
    }

    private SnowWarBotBrain() {}

    /**
     * @param canAct      the bot is on its feet and not busy making a snowball
     * @param snowballs   snowballs in hand
     * @param distanceSquared world distance (squared) to what it wants to hit
     * @param range       world distance it throws from
     */
    public static Action decide(boolean canAct, int snowballs, long distanceSquared, long range) {
        if (!canAct) {
            return Action.WAIT;
        }
        if (snowballs <= 0) {
            return Action.MAKE_SNOWBALL;
        }
        if (distanceSquared > range * range) {
            return Action.WALK;
        }
        return Action.THROW;
    }

    /**
     * Where a throw goes: on target when {@code roll} (0-99) is below the
     * accuracy, else off by {@code spread} world units.
     */
    public static int aim(int target, int accuracyPercent, int roll, int spread) {
        return roll < accuracyPercent ? target : target + spread;
    }
}
