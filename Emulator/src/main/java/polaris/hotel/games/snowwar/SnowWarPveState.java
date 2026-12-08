package polaris.hotel.games.snowwar;

/**
 * The cooperative "Snowman defence" objective of one match: a snowman the
 * players keep standing while waves of bots throw at it.
 *
 * <p>Rules: a hit by a bot costs the snowman one hit point; a new wave starts
 * only when the previous one is cleared and restores the snowman; the match is
 * lost when the snowman has no hit points left and won when the last wave is
 * cleared (or the snowman still stands when the time runs out).
 */
public final class SnowWarPveState {
    public static final int OUTCOME_RUNNING = 0;
    public static final int OUTCOME_WIN = 1;
    public static final int OUTCOME_LOSS = 2;

    private final int maxHitPoints;
    private final int totalWaves;
    private int hitPoints;
    private int wave = 0;
    private int enemiesRemaining = 0;
    private int outcome = OUTCOME_RUNNING;

    public SnowWarPveState(int maxHitPoints, int totalWaves) {
        this.maxHitPoints = Math.max(1, maxHitPoints);
        this.totalWaves = Math.max(1, totalWaves);
        this.hitPoints = this.maxHitPoints;
    }

    public int getMaxHitPoints() {
        return this.maxHitPoints;
    }

    public int getHitPoints() {
        return this.hitPoints;
    }

    public int getWave() {
        return this.wave;
    }

    public int getTotalWaves() {
        return this.totalWaves;
    }

    public int getEnemiesRemaining() {
        return this.enemiesRemaining;
    }

    public int getOutcome() {
        return this.outcome;
    }

    public boolean isRunning() {
        return this.outcome == OUTCOME_RUNNING;
    }

    /** True when the current wave is cleared and another one may follow. */
    public boolean isReadyForNextWave() {
        return this.isRunning() && this.enemiesRemaining == 0 && this.wave < this.totalWaves;
    }

    /**
     * Starts the next wave. Only the wave right after the current one is
     * accepted, and only once the current one is cleared.
     */
    public boolean startWave(int nextWave, int enemies) {
        if (!this.isRunning()
                || nextWave != this.wave + 1
                || nextWave > this.totalWaves
                || this.enemiesRemaining != 0) {
            return false;
        }
        if (enemies <= 0) {
            return false;
        }
        this.wave = nextWave;
        this.enemiesRemaining = enemies;
        this.hitPoints = this.maxHitPoints;
        return true;
    }

    /** A bot's snowball hit the snowman. Returns true when the state changed. */
    public boolean snowmanHit() {
        if (!this.isRunning() || this.hitPoints <= 0) {
            return false;
        }
        this.hitPoints--;
        if (this.hitPoints <= 0) {
            this.outcome = OUTCOME_LOSS;
        }
        return true;
    }

    /** A bot of the current wave was knocked out. Returns true when the state changed. */
    public boolean enemyKnockedOut() {
        if (!this.isRunning() || this.enemiesRemaining <= 0) {
            return false;
        }
        this.enemiesRemaining--;
        if (this.enemiesRemaining == 0 && this.wave >= this.totalWaves) {
            this.outcome = OUTCOME_WIN;
        }
        return true;
    }

    /** The match timer ran out: a snowman that still stands was defended. */
    public void timeUp() {
        if (this.isRunning()) {
            this.outcome = this.hitPoints > 0 ? OUTCOME_WIN : OUTCOME_LOSS;
        }
    }

    /** The match was cut short (everyone left, tick failure): not a win. */
    public void abandon() {
        if (this.isRunning()) {
            this.outcome = OUTCOME_LOSS;
        }
    }
}
