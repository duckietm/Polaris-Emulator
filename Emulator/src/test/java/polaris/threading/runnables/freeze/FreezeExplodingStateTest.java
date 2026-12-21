package polaris.threading.runnables.freeze;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * A freeze tile under the blast carries a five-character animation code. Anything longer reads as a different
 * animation, so the ring the code names is held inside one digit.
 */
class FreezeExplodingStateTest {

    @Test
    void theCodeIsTheExplodingAnimationTheRingAndTwoUnusedDigits() {
        assertEquals("11000", FreezeHandleSnowballExplosion.explodingState(0));
        assertEquals("11100", FreezeHandleSnowballExplosion.explodingState(1));
        assertEquals("11600", FreezeHandleSnowballExplosion.explodingState(6));
    }

    @Test
    void aRingThatWouldLengthenTheCodeIsHeldAtTheLastOneThatFits() {
        assertEquals("11900", FreezeHandleSnowballExplosion.explodingState(9));
        assertEquals("11900", FreezeHandleSnowballExplosion.explodingState(10));
        assertEquals("11900", FreezeHandleSnowballExplosion.explodingState(42));
        assertEquals("11000", FreezeHandleSnowballExplosion.explodingState(-1));
    }
}
