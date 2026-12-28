package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** Every mannequin click added another shoe, belt and jacket to the look until it could not be saved. */
class MannequinLookTest {

    private static final String PLAYER = "hr-100-61.hd-180-1.ch-210-66.lg-270-82.sh-290-80.ha-1002-70";
    private static final String MANNEQUIN = "ch-3030-62.lg-275-110.sh-305-62.wa-2001-0";

    @Test
    void theMannequinsPartsReplaceThePlayersOnes() {
        assertEquals(
                "hr-100-61.hd-180-1.ha-1002-70.ch-3030-62.lg-275-110.sh-305-62.wa-2001-0",
                InteractionMannequin.mannequinLook(PLAYER, MANNEQUIN));
    }

    @Test
    void clickingAgainGivesTheSameLook() {
        String once = InteractionMannequin.mannequinLook(PLAYER, MANNEQUIN);

        assertEquals(once, InteractionMannequin.mannequinLook(once, MANNEQUIN));
    }

    @Test
    void theHeadIsNeverTakenAndAnEmptyMannequinDoesNothing() {
        assertEquals(
                "hr-100-61.hd-180-1.ha-1002-70.ca-1-1", InteractionMannequin.mannequinLook(PLAYER, "hd-999-1.ca-1-1"));
        assertNull(InteractionMannequin.mannequinLook(PLAYER, "hd-999-1"));
        assertNull(InteractionMannequin.mannequinLook(PLAYER, " "));
    }

    @Test
    void hairAndHatsStayWithTheirWearer() {
        assertEquals("ch-210-66.lg-270-82.sh-290-80", InteractionMannequin.clothesOf(PLAYER));
        assertEquals("", InteractionMannequin.clothesOf("hr-1-1.hd-1-1"));
        assertEquals(
                InteractionMannequin.mannequinLook(PLAYER, MANNEQUIN),
                InteractionMannequin.mannequinLook(PLAYER, "hr-5-5.ha-6-6.ea-7-7." + MANNEQUIN));
    }
}
