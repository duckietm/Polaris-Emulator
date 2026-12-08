package polaris.hotel.games.snowwar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SnowWarPveStateTest {

    @Test
    void aWaveOnlyStartsRightAfterTheClearedOne() {
        SnowWarPveState state = new SnowWarPveState(10, 3);
        assertTrue(state.isReadyForNextWave());

        assertFalse(state.startWave(2, 3), "wave 2 cannot come before wave 1");
        assertFalse(state.startWave(1, 0), "a wave needs enemies");
        assertTrue(state.startWave(1, 3));
        assertEquals(1, state.getWave());
        assertEquals(3, state.getEnemiesRemaining());

        assertFalse(state.isReadyForNextWave());
        assertFalse(state.startWave(2, 4), "wave 1 is not cleared yet");
    }

    @Test
    void aNewWaveRestoresTheSnowman() {
        SnowWarPveState state = new SnowWarPveState(10, 3);
        state.startWave(1, 1);
        state.snowmanHit();
        state.snowmanHit();
        assertEquals(8, state.getHitPoints());

        state.enemyKnockedOut();
        assertTrue(state.isReadyForNextWave());
        assertTrue(state.startWave(2, 2));
        assertEquals(10, state.getHitPoints());
    }

    @Test
    void theMatchIsLostWhenTheSnowmanHasNoHitPointsLeft() {
        SnowWarPveState state = new SnowWarPveState(2, 3);
        state.startWave(1, 5);

        assertTrue(state.snowmanHit());
        assertTrue(state.isRunning());
        assertTrue(state.snowmanHit());
        assertEquals(SnowWarPveState.OUTCOME_LOSS, state.getOutcome());

        // Nothing changes once the match is decided.
        assertFalse(state.snowmanHit());
        assertFalse(state.enemyKnockedOut());
        assertEquals(0, state.getHitPoints());
        assertEquals(5, state.getEnemiesRemaining());
    }

    @Test
    void theMatchIsWonWhenTheLastWaveIsCleared() {
        SnowWarPveState state = new SnowWarPveState(5, 2);
        state.startWave(1, 1);
        state.enemyKnockedOut();
        assertTrue(state.isRunning(), "one more wave to go");

        state.startWave(2, 2);
        state.enemyKnockedOut();
        assertTrue(state.isRunning());
        state.enemyKnockedOut();
        assertEquals(SnowWarPveState.OUTCOME_WIN, state.getOutcome());
        assertFalse(state.isReadyForNextWave());
    }

    @Test
    void aSnowmanThatStandsWhenTheTimeRunsOutWasDefended() {
        SnowWarPveState state = new SnowWarPveState(5, 4);
        state.startWave(1, 3);
        state.snowmanHit();
        state.timeUp();
        assertEquals(SnowWarPveState.OUTCOME_WIN, state.getOutcome());
    }

    @Test
    void aMatchCutShortIsNotAWin() {
        SnowWarPveState state = new SnowWarPveState(5, 4);
        state.startWave(1, 3);
        state.abandon();
        assertEquals(SnowWarPveState.OUTCOME_LOSS, state.getOutcome());

        // A decided match stays decided.
        state.timeUp();
        assertEquals(SnowWarPveState.OUTCOME_LOSS, state.getOutcome());
    }
}
