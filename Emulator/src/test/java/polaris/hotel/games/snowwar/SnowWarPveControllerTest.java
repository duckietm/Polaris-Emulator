package polaris.hotel.games.snowwar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import polaris.hotel.games.snowwar.events.SnowWarBotRemovedEvent;
import polaris.hotel.games.snowwar.events.SnowWarBotSpawnEvent;
import polaris.hotel.games.snowwar.events.SnowWarGameEvent;
import polaris.hotel.games.snowwar.events.SnowWarPveStatusEvent;
import polaris.hotel.games.snowwar.mapping.SnowWarMap;
import polaris.hotel.games.snowwar.objects.SnowWarSnowballObject;

/** Waves and bots of the cooperative mode, against a stand-in match on an open 30x30 arena. */
class SnowWarPveControllerTest {
    private static final int FIRST_WAVE_TURN = 21;

    private final SnowWarMap map =
            new SnowWarMap(1, Collections.nCopies(30, "0".repeat(30)), List.of(), List.of(), List.of());
    private final List<SnowWarGamePlayer> players = new ArrayList<>();
    private final List<SnowWarGameEvent> queued = new ArrayList<>();
    private SnowWarGame game;
    private SnowWarGameTask task;
    private SnowWarPveController controller;
    private int objectIds = 0;
    private int botIds = 0;
    private int turn = 0;

    @BeforeEach
    void setUp() {
        this.game = mock(SnowWarGame.class);
        this.task = mock(SnowWarGameTask.class);
        when(this.game.getMap()).thenReturn(this.map);
        when(this.game.nextObjectId()).thenAnswer(call -> ++this.objectIds);
        when(this.game.getActivePlayers()).thenAnswer(call -> new ArrayList<>(this.players));
        when(this.game.getBots()).thenAnswer(call -> new ArrayList<>(this.players));
        when(this.game.addBot(anyString(), anyString(), anyString())).thenAnswer(call -> {
            SnowWarGamePlayer bot = new SnowWarGamePlayer(
                    -(900_000 + ++this.botIds),
                    ++this.objectIds,
                    SnowWarPveController.BOT_TEAM,
                    call.getArgument(0),
                    call.getArgument(1),
                    call.getArgument(2));
            this.players.add(bot);
            return bot;
        });
        doAnswer(call -> this.players.remove(call.<SnowWarGamePlayer>getArgument(0)))
                .when(this.game)
                .removeBot(any());
        doAnswer(call -> this.queued.add(call.getArgument(0))).when(this.task).queueEvent(any());

        // Two waves, two bots in the first, bots that never miss and never go for players.
        Map<String, Integer> values = Map.of(
                "gamecenter.snowwar.pve.waves", 2,
                "gamecenter.snowwar.pve.snowman.hitpoints", 3,
                "gamecenter.snowwar.pve.bot.accuracy.percent", 100,
                "gamecenter.snowwar.pve.bot.aggro.percent", 0,
                "gamecenter.snowwar.pve.wave.delay.seconds", 1);
        this.controller =
                new SnowWarPveController(this.game, SnowWarPveSettings.read(values::getOrDefault), new Random(7));
        assertEquals(new SnowWarPoint(15, 15), this.controller.placeSnowman());
    }

    @AfterEach
    void forgetTheBots() {
        for (int id = 1; id <= this.botIds; id++) {
            SnowWarPlayers.remove(-(900_000 + id));
        }
    }

    private void runTo(int turn) {
        while (this.turn < turn) {
            this.controller.tick(++this.turn, this.task);
        }
    }

    private long count(Class<? extends SnowWarGameEvent> type) {
        return this.queued.stream().filter(type::isInstance).count();
    }

    @Test
    void theSnowmanBlocksItsTileOnly() {
        assertTrue(this.controller.blocks(new SnowWarPoint(15, 15)));
        assertFalse(this.controller.blocks(new SnowWarPoint(15, 16)));
        assertNotNull(this.controller.getSnowman());
    }

    @Test
    void theFirstWaveEntersAFewSecondsIntoTheMatch() {
        this.runTo(FIRST_WAVE_TURN - 1);
        assertTrue(this.players.isEmpty());

        this.controller.tick(FIRST_WAVE_TURN, this.task);
        assertEquals(2, this.players.size());
        assertEquals(2, this.count(SnowWarBotSpawnEvent.class));
        assertEquals(1, this.count(SnowWarPveStatusEvent.class));
        assertEquals(1, this.controller.getState().getWave());
        assertEquals(2, this.controller.getState().getEnemiesRemaining());

        for (SnowWarGamePlayer bot : this.players) {
            assertTrue(bot.isBot());
            assertTrue(bot.getUserId() < 0);
            assertEquals(SnowWarPveController.BOT_TEAM, bot.getTeamId());
            assertEquals(2, bot.getAttributes().getHealth().get());
            assertEquals(2, bot.getAttributes().getPendingHealth());
            assertNotNull(bot.getAvatar());
            assertTrue(
                    bot.getAttributes().getCurrentPosition().getDistanceSquared(new SnowWarPoint(15, 15)) > 25,
                    "enters away from the snowman");
        }
    }

    @Test
    void aBotWalksToTheSnowmanAndThrowsAtItFromInRange() {
        this.runTo(FIRST_WAVE_TURN + 6);
        // Far away: ordered to walk to a tile of the ring around the snowman, no throw.
        verify(this.game, never()).throwSnowball(any(), anyInt(), anyInt(), anyInt());
        verify(this.game, atLeastOnce()).applyWalk(eq(this.players.getFirst()), anyInt(), anyInt());

        // Stand next to the snowman: the bot throws at the snowman's tile once its throw is due.
        SnowWarGamePlayer bot = this.players.getFirst();
        bot.getAttributes().setCurrentPosition(new SnowWarPoint(15, 18));
        bot.getAttributes().setWorldPosition(new SnowWarPoint(15 * 3200, 18 * 3200));
        this.runTo(FIRST_WAVE_TURN + 60);
        verify(this.game, atLeastOnce()).throwSnowball(bot, 15 * 3200, 15 * 3200, SnowWarConstants.TRAJECTORY_DEFAULT);
    }

    @Test
    void aBotWithoutSnowballsMakesOne() {
        this.runTo(FIRST_WAVE_TURN);
        SnowWarGamePlayer bot = this.players.getFirst();
        bot.getAttributes().getSnowballCount().set(0);

        this.runTo(FIRST_WAVE_TURN + 6);
        verify(this.game, atLeastOnce()).applyCreateSnowball(bot);
    }

    @Test
    void onlyABotsSnowballHurtsTheSnowman() {
        this.runTo(FIRST_WAVE_TURN);
        SnowWarGamePlayer bot = this.players.getFirst();
        SnowWarGamePlayer human = mock(SnowWarGamePlayer.class);
        when(human.isBot()).thenReturn(false);
        List<SnowWarGameEvent> events = new ArrayList<>();
        SnowWarPoint tile = new SnowWarPoint(15, 15);

        // A player's ball is stopped by the snowman and does nothing to it.
        assertTrue(this.controller.absorbSnowball(tile, this.ballAt(human, 15 * 3200, 15 * 3200, 1000), events));
        assertEquals(3, this.controller.getState().getHitPoints());
        assertTrue(events.isEmpty());

        // A ball flying over it, or on another tile, passes.
        assertFalse(this.controller.absorbSnowball(tile, this.ballAt(bot, 15 * 3200, 15 * 3200, 9000), events));
        assertFalse(this.controller.absorbSnowball(
                new SnowWarPoint(14, 15), this.ballAt(bot, 14 * 3200, 15 * 3200, 1000), events));

        // A bot's ball costs a hit point each; the third one fells the snowman.
        for (int hit = 1; hit <= 3; hit++) {
            assertTrue(this.controller.absorbSnowball(tile, this.ballAt(bot, 15 * 3200, 15 * 3200, 1000), events));
            assertEquals(3 - hit, this.controller.getState().getHitPoints());
            assertEquals(hit, events.size());
        }
        assertEquals(SnowWarPveState.OUTCOME_LOSS, this.controller.getState().getOutcome());
    }

    @Test
    void knockedOutBotsLeaveAndTheNextWaveFollowsUntilTheLastOneIsCleared() {
        this.runTo(FIRST_WAVE_TURN);
        List<SnowWarGameEvent> events = new ArrayList<>();

        // Wave 1: both bots go down.
        for (SnowWarGamePlayer bot : new ArrayList<>(this.players)) {
            this.knockOut(bot, events);
        }
        assertEquals(0, this.controller.getState().getEnemiesRemaining());
        assertTrue(this.controller.getState().isRunning(), "one more wave to go");

        // They lie in the snow for a moment, then are taken off the arena.
        this.controller.tick(++this.turn, this.task);
        assertEquals(2, this.players.size());
        for (SnowWarGamePlayer bot : this.players) {
            bot.getAttributes()
                    .setActivityTimer(SnowWarConstants.STUNNED_TIMER - SnowWarConstants.PVE_BOT_KNOCKOUT_FRAMES);
        }
        this.controller.tick(++this.turn, this.task);
        assertEquals(2, this.count(SnowWarBotRemovedEvent.class));

        // Wave 2 comes after the delay, one bot bigger.
        for (int wait = 0; wait < 10 && this.controller.getState().getWave() == 1; wait++) {
            this.controller.tick(++this.turn, this.task);
        }
        assertEquals(2, this.controller.getState().getWave());
        assertEquals(3, this.players.size());
        assertEquals(3, this.controller.getState().getHitPoints(), "the snowman is restored");

        for (SnowWarGamePlayer bot : new ArrayList<>(this.players)) {
            this.knockOut(bot, events);
        }
        assertEquals(SnowWarPveState.OUTCOME_WIN, this.controller.getState().getOutcome());
        assertEquals(5, events.size(), "one status event per knocked-out bot");

        // Nothing more happens once the match is decided.
        int before = this.queued.size();
        this.controller.tick(++this.turn, this.task);
        assertEquals(before, this.queued.size());
    }

    private void knockOut(SnowWarGamePlayer bot, List<SnowWarGameEvent> events) {
        bot.getAttributes().setActivityState(SnowWarActivityState.STUNNED);
        bot.getAttributes().setActivityTimer(SnowWarConstants.STUNNED_TIMER);
        this.controller.onBotKnockedOut(events);
    }

    private SnowWarSnowballObject ballAt(SnowWarGamePlayer thrower, int worldX, int worldY, int height) {
        SnowWarSnowballObject ball = mock(SnowWarSnowballObject.class);
        when(ball.getThrower()).thenReturn(thrower);
        when(ball.getLocH()).thenReturn(worldX);
        when(ball.getLocV()).thenReturn(worldY);
        when(ball.getHeight()).thenReturn(height);
        return ball;
    }
}
