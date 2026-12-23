package polaris.hotel.wiredofficial;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;

class WiredRandomPicksTest {
    @Test
    void everyTakerGetsAnotherTargetWhileThereAreEnough() {
        List<Integer> targets = List.of(1, 2, 3, 4);
        assertEquals(4, new HashSet<>(WiredRandomPicks.deal(targets, 4)).size());
        List<Integer> shared = WiredRandomPicks.deal(targets, 9);
        assertEquals(9, shared.size());
        assertEquals(new HashSet<>(targets), new HashSet<>(shared));
        assertTrue(WiredRandomPicks.deal(List.of(), 3).isEmpty());
        assertNull(WiredRandomPicks.one(List.of()));
    }
}
