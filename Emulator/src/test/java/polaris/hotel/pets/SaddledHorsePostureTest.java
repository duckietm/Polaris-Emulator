package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.pets.actions.ActionDown;
import polaris.hotel.pets.actions.ActionNest;
import polaris.hotel.pets.actions.ActionPlayDead;
import polaris.hotel.pets.actions.ActionRoll;
import polaris.hotel.pets.actions.ActionSit;

/** A saddled horse stays on its feet: sit, down, nest, roll and play dead are refused. */
class SaddledHorsePostureTest {

    private static Pet pet(boolean canSitOrLie) {
        Pet pet = mock(Pet.class);
        when(pet.canSitOrLie()).thenReturn(canSitOrLie);
        return pet;
    }

    @Test
    void aSaddledHorseRefusesEveryPostureCommand() {
        Pet saddled = pet(false);

        assertTrue(PetCommand.blockedByPosture(saddled, new ActionSit()));
        assertTrue(PetCommand.blockedByPosture(saddled, new ActionDown()));
        assertTrue(PetCommand.blockedByPosture(saddled, new ActionNest()));
        assertTrue(PetCommand.blockedByPosture(saddled, new ActionRoll()));
        assertTrue(PetCommand.blockedByPosture(saddled, new ActionPlayDead()));
    }

    @Test
    void otherPetsStillSitAndLie() {
        assertFalse(PetCommand.blockedByPosture(pet(true), new ActionSit()));
        assertFalse(PetCommand.blockedByPosture(pet(true), new ActionDown()));
    }

    @Test
    void onlyTheSaddleKeepsAHorseStanding() {
        HorsePet horse = mock(HorsePet.class, org.mockito.Answers.CALLS_REAL_METHODS);
        horse.hasSaddle(false);
        assertTrue(horse.canSitOrLie());

        horse.hasSaddle(true);
        assertFalse(horse.canSitOrLie());
    }
}
