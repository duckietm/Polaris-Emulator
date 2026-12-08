package polaris.hotel.games.snowwar;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import polaris.hotel.games.snowwar.SnowWarBotBrain.Action;

class SnowWarBotBrainTest {

    @Test
    void aBotThatIsDownOrBusyWaits() {
        assertEquals(Action.WAIT, SnowWarBotBrain.decide(false, 3, 0, 18_000));
    }

    @Test
    void aBotWithoutSnowballsMakesOneFirst() {
        assertEquals(Action.MAKE_SNOWBALL, SnowWarBotBrain.decide(true, 0, 0, 18_000));
    }

    @Test
    void aBotWalksUntilItsTargetIsInRangeAndThenThrows() {
        long range = 18_000;
        assertEquals(Action.WALK, SnowWarBotBrain.decide(true, 2, (range * range) + 1, range));
        assertEquals(Action.THROW, SnowWarBotBrain.decide(true, 2, range * range, range));
    }

    @Test
    void aThrowMissesWhenTheRollIsAboveTheAccuracy() {
        assertEquals(1000, SnowWarBotBrain.aim(1000, 60, 59, 4800));
        assertEquals(5800, SnowWarBotBrain.aim(1000, 60, 60, 4800));
        assertEquals(-3800, SnowWarBotBrain.aim(1000, 0, 0, -4800));
    }
}
