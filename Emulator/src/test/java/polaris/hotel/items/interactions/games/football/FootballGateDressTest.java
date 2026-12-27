package polaris.hotel.items.interactions.games.football;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** A gate with one outfit undressed the other gender, and a shirt and trousers took off the shoes as well. */
class FootballGateDressTest {
    private static final String PLAYER = "hd-180-1.hr-100-61.ch-210-66.lg-270-82.sh-290-80.cc-886-62";

    @Test
    void onlyTheClothesOfTheGateAreReplaced() {
        assertEquals(
                "hd-180-1.hr-100-61.sh-290-80.cc-886-62.ch-3109-92-1408.lg-3116-82-1408",
                InteractionFootballGate.dressed(PLAYER, "hd-99999-99999.ch-3109-92-1408.lg-3116-82-1408"));
    }

    @Test
    void aGateWithoutAnOutfitChangesNothing() {
        assertNull(InteractionFootballGate.dressed(PLAYER, ""));
        assertNull(InteractionFootballGate.dressed(PLAYER, "hd-99999-99999"));
    }
}
