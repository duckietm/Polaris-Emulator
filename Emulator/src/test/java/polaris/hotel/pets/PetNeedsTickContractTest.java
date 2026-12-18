package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * Hunger, thirst and energy move on a timer the pet keeps as a unix timestamp. Compared bare instead of as an
 * elapsed difference the gate is always open, and a pet starves in a few seconds of room cycles.
 */
class PetNeedsTickContractTest {
    private static String pet() throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/hotel/pets/Pet.java"));
    }

    @Test
    void theNeedsGateMeasuresElapsedSecondsAndNotTheTimestampItself() throws Exception {
        String pet = pet();

        assertTrue(pet.contains("private int tickTimeout = Emulator.getIntUnixTimestamp();"));
        assertTrue(pet.contains("} else if (time - this.tickTimeout >= 5) {"));
        assertFalse(pet.contains("if (this.tickTimeout >= 5)"));
    }

    @Test
    void theGateIsRearmedWithTheTimeItJustCompared() throws Exception {
        String pet = pet();
        int gate = pet.indexOf("} else if (time - this.tickTimeout >= 5) {");

        assertTrue(gate > 0);
        // Without this the difference never resets and the gate stays open for good.
        assertTrue(pet.indexOf("this.tickTimeout = time;", gate) > gate);
    }
}
