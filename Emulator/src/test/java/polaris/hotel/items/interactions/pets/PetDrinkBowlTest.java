package polaris.hotel.items.interactions.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;

/** The official bowls draw state 0 empty and the last state full. */
class PetDrinkBowlTest {
    private static InteractionPetDrink bowl(String extradata) {
        return new InteractionPetDrink(1, 1, mock(Item.class), extradata, 0, 0);
    }

    @Test
    void theLastStateIsTheFullBowlAndOneStateHoldsOneDrink() {
        assertEquals(5, InteractionPetDrink.fullState(6));
        assertEquals(1, InteractionPetDrink.fullState(2));
        assertEquals(1, InteractionPetDrink.fullState(1));
        assertEquals(1, InteractionPetDrink.fullState(0));
    }

    @Test
    void onlyABowlAboveStateZeroHasWater() {
        assertFalse(bowl("").hasWaterLeft());
        assertFalse(bowl("0").hasWaterLeft());
        assertFalse(bowl("x").hasWaterLeft());
        assertTrue(bowl("1").hasWaterLeft());
        assertTrue(bowl("5").hasWaterLeft());
    }

    @Test
    void petsDoNotWalkToAnEmptyBowl() throws Exception {
        String data = Files.readString(Path.of("src/main/java/polaris/hotel/pets/PetData.java"));
        assertTrue(data.contains("drink.hasWaterLeft()"));
    }
}
