package polaris.hotel.users.clothingvalidation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SoldClothingCheckTest {

    // From the redeem log: the cerberus (6178) and mystic dragon (6299) companions are sold sets.
    private static final Set<Integer> SOLD = Set.of(6178, 6299, 3322);
    private static final String LOOK = "sha-1003-88.lg-285-89.ch-3032-1334-109.hd-180-1359.hr-891-1342.pt-6299-1408";

    @Test
    void findsASoldSetThePlayerHasNotBoughtOrRedeemed() {
        assertEquals(List.of(6299), SoldClothingCheck.unownedSoldSets(LOOK, SOLD::contains, new IntOpenHashSet()));
    }

    @Test
    void letsAnOwnedSoldSetAndEveryFreeSetThrough() {
        assertEquals(
                List.of(),
                SoldClothingCheck.unownedSoldSets(LOOK, SOLD::contains, new IntOpenHashSet(new int[] {6299})));
        assertEquals(List.of(), SoldClothingCheck.unownedSoldSets("hd-180-1.ch-210-66", SOLD::contains, null));
    }

    @Test
    void skipsPartsThatAreNoSet() {
        assertEquals(
                List.of(3322),
                SoldClothingCheck.unownedSoldSets("ha-3322-1..hr.xx-abc-1.ha-3322-2", SOLD::contains, null));
        assertEquals(List.of(), SoldClothingCheck.unownedSoldSets("", SOLD::contains, null));
    }
}
