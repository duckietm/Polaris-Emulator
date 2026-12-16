package polaris.hotel.games.freeze;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** A block hit at the centre of a blast (delay 0) had a state its power-up could not be read from. */
class FreezeBlockStateTest {

    @Test
    void theDelayIsAlwaysThreeDigitsSoThePowerUpCanBeRead() {
        assertEquals("4000", FreezeGame.explodedBlockState(3, 0));
        assertEquals("4100", FreezeGame.explodedBlockState(3, 100));
        assertEquals("1200", FreezeGame.explodedBlockState(0, 200));

        // As InteractionFreezeBlock reads it when a player walks on.
        assertEquals(4, Integer.parseInt(FreezeGame.explodedBlockState(3, 0)) / 1000);
    }
}
