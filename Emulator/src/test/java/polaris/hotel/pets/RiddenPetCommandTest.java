package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.sql.ResultSet;
import org.junit.jupiter.api.Test;
import polaris.hotel.pets.actions.ActionFree;
import polaris.hotel.pets.actions.ActionSit;

/** A ridden horse does not listen to "free"; any other command first puts the rider down. */
class RiddenPetCommandTest {
    private static PetCommand command(PetAction action) throws Exception {
        return new PetCommand(mock(ResultSet.class), action);
    }

    @Test
    void freeIsIgnoredWhileRidden() throws Exception {
        assertTrue(Pet.ignoredWhileRidden(command(mock(ActionFree.class))));
    }

    @Test
    void otherCommandsAreNot() throws Exception {
        assertFalse(Pet.ignoredWhileRidden(command(mock(ActionSit.class))));
        assertFalse(Pet.ignoredWhileRidden(null));
    }
}
