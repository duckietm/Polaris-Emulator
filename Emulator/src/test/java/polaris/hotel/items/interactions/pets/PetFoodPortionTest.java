package polaris.hotel.items.interactions.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** Pet food is eaten down to its last state, the empty bowl, which stays in the room. */
class PetFoodPortionTest {

    @Test
    void lastStateIsTheEmptyBowl() {
        assertTrue(InteractionPetFood.hasPortionLeft(0, 4));
        assertTrue(InteractionPetFood.hasPortionLeft(2, 4));
        assertFalse(InteractionPetFood.hasPortionLeft(3, 4));
        assertFalse(InteractionPetFood.hasPortionLeft(4, 4));
    }

    @Test
    void foodWithOneStateOrNoneIsASinglePortion() {
        for (int stateCount : new int[] {0, 1, 2}) {
            assertTrue(InteractionPetFood.hasPortionLeft(0, stateCount));
            assertFalse(InteractionPetFood.hasPortionLeft(1, stateCount));
        }
    }

    @Test
    void unreadableStateCountsAsFull() {
        assertEquals(0, InteractionPetFood.portionState(""));
        assertEquals(0, InteractionPetFood.portionState("x"));
        assertEquals(0, InteractionPetFood.portionState("-3"));
        assertEquals(2, InteractionPetFood.portionState("2"));
    }

    @Test
    void eatingNeverDeletesTheFood() throws Exception {
        String eat = Files.readString(Path.of("src/main/java/polaris/threading/runnables/PetEatAction.java"));
        assertFalse(eat.contains("QueryDeleteUserItem"));
        assertFalse(eat.contains("removeUserItem"));
        assertTrue(eat.contains("InteractionPetFood.hasPortionLeft("));

        String data = Files.readString(Path.of("src/main/java/polaris/hotel/pets/PetData.java"));
        assertTrue(data.contains("food.hasPortionLeft()"), "pets must not walk to an empty bowl");
    }
}
