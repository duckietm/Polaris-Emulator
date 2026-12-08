package polaris.hotel.games.snowwar;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import polaris.hotel.games.snowwar.events.SnowWarBotRemovedEvent;
import polaris.hotel.games.snowwar.events.SnowWarBotSpawnEvent;
import polaris.hotel.games.snowwar.events.SnowWarGameEvent;
import polaris.hotel.games.snowwar.events.SnowWarPveStatusEvent;
import polaris.hotel.games.snowwar.mapping.SnowWarMap;
import polaris.hotel.games.snowwar.mapping.SnowWarTile;
import polaris.hotel.games.snowwar.objects.SnowWarAvatarObject;
import polaris.hotel.games.snowwar.objects.SnowWarSnowballObject;
import polaris.hotel.games.snowwar.objects.SnowWarSnowmanObject;

/**
 * Runs the cooperative "Snowman defence" mode of one match: places the
 * snowman, sends in the waves and plays the bots. Bots are ordinary avatars
 * without a hotel user: they walk, make snowballs and throw through the same
 * actions and events as players, so the client needs nothing special to show
 * them.
 *
 * <p>Everything here runs on the game tick, under the task's monitor.
 */
final class SnowWarPveController {
    static final int HUMAN_TEAM = 0;
    static final int BOT_TEAM = 1;

    /** Bots throw from inside the quick-throw range. */
    private static final int THROW_RANGE = 18_000;

    private static final int AGGRO_RANGE = 16_000;
    private static final int MISS_SPREAD = 4_800;
    private static final int DECISION_TICKS = 3;
    private static final int FIRST_WAVE_TICKS = 20;
    private static final int STUCK_DECISIONS = 3;
    private static final int ESCAPE_RADIUS = 4;
    private static final int BOT_START_SNOWBALLS = 2;

    private static final String[][] BOT_LOOKS = {
        {"hr-115-42.hd-190-1.ch-215-62.lg-285-91.sh-290-62", "M"},
        {"hr-100-61.hd-180-2.ch-210-66.lg-270-82.sh-300-64", "M"},
        {"hr-515-33.hd-600-1.ch-635-70.lg-716-66.sh-730-62", "F"},
        {"hr-545-45.hd-605-2.ch-630-62.lg-695-82.sh-735-64", "F"}
    };

    private final SnowWarGame game;
    private final SnowWarPveSettings settings;
    private final SnowWarPveState state;
    private final Random random;
    private final Map<Integer, Mind> minds = new HashMap<>();
    private SnowWarSnowmanObject snowman;
    private SnowWarPoint snowmanTile;
    private List<SnowWarPoint> attackTiles = List.of();
    private int nextWaveTurn = -1;
    private int botsCreated = 0;
    private boolean statusChanged = false;

    /** What one bot is up to. */
    private static final class Mind {
        private SnowWarPoint goal;
        private SnowWarPoint lastTile;
        private int nextDecisionTurn;
        private int nextThrowTurn;
        private int stuck;
        private boolean ordered;
        private boolean detour;
        private boolean reposition;
        private boolean aggro;
    }

    SnowWarPveController(SnowWarGame game, SnowWarPveSettings settings, Random random) {
        this.game = game;
        this.settings = settings;
        this.state = new SnowWarPveState(settings.snowmanHitPoints(), settings.waves());
        this.random = random;
    }

    SnowWarPveState getState() {
        return this.state;
    }

    SnowWarPveSettings getSettings() {
        return this.settings;
    }

    SnowWarSnowmanObject getSnowman() {
        return this.snowman;
    }

    /** Puts the snowman on the arena; called once, before the players get their spawns. */
    SnowWarPoint placeSnowman() {
        SnowWarMap map = this.game.getMap();
        this.snowmanTile = SnowWarPveLayout.pickSnowmanTile(map);
        if (this.snowmanTile == null) {
            this.state.abandon();
            return null;
        }
        this.attackTiles = SnowWarPveLayout.attackTiles(map, this.snowmanTile);
        this.snowman = new SnowWarSnowmanObject(
                this.game.nextObjectId(), this.snowmanTile.getX(), this.snowmanTile.getY(), 4, this.state);
        return this.snowmanTile;
    }

    /** The snowman's tile cannot be walked on. */
    boolean blocks(SnowWarPoint tile) {
        return this.snowmanTile != null && this.snowmanTile.equals(tile);
    }

    // ========================================================================
    // Hooks from the game tick
    // ========================================================================

    /** Once per tick, before the subturns: knocked-out bots, waves and what each bot does next. */
    void tick(int turn, SnowWarGameTask task) {
        if (!this.state.isRunning()) {
            return;
        }
        this.removeKnockedOutBots(task);
        this.runWaves(turn, task);
        for (SnowWarGamePlayer bot : this.game.getBots()) {
            this.think(bot, turn);
        }
        if (this.statusChanged) {
            this.statusChanged = false;
            task.queueEvent(new SnowWarPveStatusEvent(this.state));
        }
    }

    /** A snowball reached {@code tile}: the snowman stops it, and a bot's ball costs a hit point. */
    boolean absorbSnowball(SnowWarPoint tile, SnowWarSnowballObject ball, List<SnowWarGameEvent> subturnEvents) {
        if (this.snowman == null || !this.blocks(tile) || !this.snowman.testCollision(ball)) {
            return false;
        }
        if (ball.getThrower().isBot() && this.state.snowmanHit()) {
            subturnEvents.add(new SnowWarPveStatusEvent(this.state));
        }
        return true;
    }

    /** A bot took its last hit. */
    void onBotKnockedOut(List<SnowWarGameEvent> subturnEvents) {
        if (this.state.enemyKnockedOut()) {
            subturnEvents.add(new SnowWarPveStatusEvent(this.state));
        }
    }

    // ========================================================================
    // Waves
    // ========================================================================

    private void removeKnockedOutBots(SnowWarGameTask task) {
        int removeAt = SnowWarConstants.STUNNED_TIMER - SnowWarConstants.PVE_BOT_KNOCKOUT_FRAMES;
        for (SnowWarGamePlayer bot : this.game.getBots()) {
            SnowWarAttributes attr = bot.getAttributes();
            if (attr.getActivityState() == SnowWarActivityState.STUNNED && attr.getActivityTimer() <= removeAt) {
                this.game.removeBot(bot);
                this.minds.remove(bot.getUserId());
                task.queueEvent(new SnowWarBotRemovedEvent(bot.getObjectId()));
            }
        }
    }

    private void runWaves(int turn, SnowWarGameTask task) {
        if (!this.state.isReadyForNextWave()) {
            return;
        }
        if (this.nextWaveTurn < 0) {
            this.nextWaveTurn = turn + (this.state.getWave() == 0 ? FIRST_WAVE_TICKS : this.settings.waveDelayTicks());
            return;
        }
        if (turn < this.nextWaveTurn) {
            return;
        }

        List<SnowWarPoint> taken = new ArrayList<>();
        int humans = 0;
        for (SnowWarGamePlayer player : this.game.getActivePlayers()) {
            taken.add(player.getAttributes().getCurrentPosition());
            if (!player.isBot()) {
                humans++;
            }
        }
        List<SnowWarPoint> spawns = SnowWarPveLayout.spawnTiles(this.game.getMap(), this.snowmanTile, taken);
        int wave = this.state.getWave() + 1;
        int count = Math.min(this.settings.enemiesForWave(wave, humans), spawns.size());
        if (!this.state.startWave(wave, count)) {
            return;
        }
        this.nextWaveTurn = -1;
        this.statusChanged = true;

        for (int index = 0; index < count; index++) {
            SnowWarPoint spawn = spawns.remove(this.random.nextInt(spawns.size()));
            String[] look = BOT_LOOKS[this.botsCreated % BOT_LOOKS.length];
            this.botsCreated++;
            SnowWarGamePlayer bot = this.game.addBot("Snow bandit " + this.botsCreated, look[0], look[1]);

            SnowWarAttributes attr = bot.getAttributes();
            attr.resetForSpawn(spawn);
            attr.getHealth().set(this.settings.botHealth());
            attr.setPendingHealth(this.settings.botHealth());
            attr.getSnowballCount().set(BOT_START_SNOWBALLS);
            attr.setRotation(SnowWarMath.direction360To8(SnowWarMath.getAngleFromComponents(
                    SnowWarMath.tileToWorld(this.snowmanTile.getX())
                            - attr.getWorldPosition().getX(),
                    SnowWarMath.tileToWorld(this.snowmanTile.getY())
                            - attr.getWorldPosition().getY())));
            bot.setAvatar(new SnowWarAvatarObject(this.game, bot));

            Mind mind = new Mind();
            mind.nextDecisionTurn = turn + 2 + index;
            mind.nextThrowTurn = turn + this.nextThrowDelay();
            mind.aggro = this.rollAggro();
            this.minds.put(bot.getUserId(), mind);

            task.queueEvent(new SnowWarBotSpawnEvent(bot));
        }
    }

    // ========================================================================
    // Bots
    // ========================================================================

    private void think(SnowWarGamePlayer bot, int turn) {
        Mind mind = this.minds.get(bot.getUserId());
        if (mind == null || turn < mind.nextDecisionTurn) {
            return;
        }
        mind.nextDecisionTurn = turn + DECISION_TICKS;

        SnowWarAttributes attr = bot.getAttributes();
        SnowWarPoint position = attr.getWorldPosition();
        int targetX = SnowWarMath.tileToWorld(this.snowmanTile.getX());
        int targetY = SnowWarMath.tileToWorld(this.snowmanTile.getY());
        if (mind.aggro) {
            SnowWarPoint human = this.nearestHuman(position);
            if (human != null) {
                targetX = human.getX();
                targetY = human.getY();
            }
        }

        boolean canAct = attr.isWalkableState();
        if (canAct && mind.reposition && attr.getSnowballCount().get() > 0) {
            // Moving to another spot after a throw; done once it gets there or gives up.
            if (!attr.getCurrentPosition().equals(mind.goal) && mind.stuck < STUCK_DECISIONS) {
                this.walk(bot, mind, attr);
                return;
            }
            mind.reposition = false;
        }

        long distanceSquared = distanceSquared(position, targetX, targetY);
        switch (SnowWarBotBrain.decide(canAct, attr.getSnowballCount().get(), distanceSquared, THROW_RANGE)) {
            case MAKE_SNOWBALL -> {
                if (attr.isWalking() && bot.getAvatar() != null) {
                    bot.getAvatar().stopWalking();
                }
                this.game.applyCreateSnowball(bot);
            }
            case WALK -> this.walk(bot, mind, attr);
            case THROW -> {
                if (turn < mind.nextThrowTurn) {
                    return;
                }
                int roll = this.random.nextInt(100);
                int aimX = SnowWarBotBrain.aim(targetX, this.settings.botAccuracyPercent(), roll, this.missSpread());
                int aimY = SnowWarBotBrain.aim(targetY, this.settings.botAccuracyPercent(), roll, this.missSpread());
                this.game.throwSnowball(bot, aimX, aimY, SnowWarConstants.TRAJECTORY_DEFAULT);
                mind.nextThrowTurn = turn + this.nextThrowDelay();
                mind.aggro = this.rollAggro();
                if (!this.attackTiles.isEmpty() && this.random.nextInt(100) < 40) {
                    mind.goal = this.attackTiles.get(this.random.nextInt(this.attackTiles.size()));
                    mind.reposition = true;
                    mind.stuck = 0;
                    mind.ordered = false;
                }
            }
            default -> {
                // Busy (making a snowball) or down.
            }
        }
    }

    /**
     * Walks towards the bot's spot near the snowman. The arena pathfinder only
     * ever steps closer to the goal, so a bot behind a wall would stand still:
     * one that makes no progress first sidesteps to a random tile nearby, then
     * tries another spot.
     */
    private void walk(SnowWarGamePlayer bot, Mind mind, SnowWarAttributes attr) {
        SnowWarPoint current = attr.getCurrentPosition();
        boolean progressed = !current.equals(mind.lastTile);
        mind.lastTile = current;

        if (attr.isWalking()) {
            if (progressed) {
                mind.stuck = 0;
                return;
            }
            if (++mind.stuck < STUCK_DECISIONS) {
                return;
            }
        } else if (mind.ordered && !progressed) {
            mind.stuck = STUCK_DECISIONS;
        }

        boolean stuck = mind.stuck >= STUCK_DECISIONS;
        if (mind.goal == null || stuck || current.equals(mind.goal)) {
            mind.detour = stuck && !mind.detour;
            SnowWarPoint next = mind.detour ? this.escapeTile(current) : this.randomAttackTile();
            if (next == null) {
                return;
            }
            mind.goal = next;
            if (!mind.reposition) {
                mind.stuck = 0;
            }
        }

        this.game.applyWalk(bot, SnowWarMath.tileToWorld(mind.goal.getX()), SnowWarMath.tileToWorld(mind.goal.getY()));
        mind.ordered = true;
    }

    private SnowWarPoint randomAttackTile() {
        if (this.attackTiles.isEmpty()) {
            return null;
        }
        return this.attackTiles.get(this.random.nextInt(this.attackTiles.size()));
    }

    private SnowWarPoint escapeTile(SnowWarPoint from) {
        List<SnowWarPoint> candidates = new ArrayList<>();
        for (int dy = -ESCAPE_RADIUS; dy <= ESCAPE_RADIUS; dy++) {
            for (int dx = -ESCAPE_RADIUS; dx <= ESCAPE_RADIUS; dx++) {
                SnowWarPoint candidate = from.add(dx, dy);
                SnowWarTile tile = this.game.getMap().getTile(candidate);
                if ((dx != 0 || dy != 0) && tile != null && tile.isWalkable() && !this.blocks(candidate)) {
                    candidates.add(candidate);
                }
            }
        }
        return candidates.isEmpty() ? null : candidates.get(this.random.nextInt(candidates.size()));
    }

    /** World position of the closest player a snowball can hurt right now, within reach. */
    private SnowWarPoint nearestHuman(SnowWarPoint from) {
        SnowWarPoint nearest = null;
        long best = (long) AGGRO_RANGE * AGGRO_RANGE;
        for (SnowWarGamePlayer player : this.game.getActivePlayers()) {
            if (player.isBot() || !player.getAttributes().isDamageable()) {
                continue;
            }
            SnowWarPoint position = player.getAttributes().getWorldPosition();
            long distance = distanceSquared(from, position.getX(), position.getY());
            if (distance <= best) {
                best = distance;
                nearest = position;
            }
        }
        return nearest;
    }

    private int nextThrowDelay() {
        int span = this.settings.botThrowMaxTicks() - this.settings.botThrowMinTicks();
        return this.settings.botThrowMinTicks() + (span > 0 ? this.random.nextInt(span + 1) : 0);
    }

    private boolean rollAggro() {
        return this.random.nextInt(100) < this.settings.botAggroPercent();
    }

    private int missSpread() {
        return this.random.nextBoolean() ? MISS_SPREAD : -MISS_SPREAD;
    }

    private static long distanceSquared(SnowWarPoint from, int worldX, int worldY) {
        long deltaX = (long) worldX - from.getX();
        long deltaY = (long) worldY - from.getY();
        return (deltaX * deltaX) + (deltaY * deltaY);
    }
}
