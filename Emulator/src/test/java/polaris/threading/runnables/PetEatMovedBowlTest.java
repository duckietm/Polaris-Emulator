package polaris.threading.runnables;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.pets.InteractionPetFood;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetTasks;
import polaris.hotel.rooms.Room;

/** A pet kept eating from a bowl that was picked up or moved away from it, bite after bite. */
class PetEatMovedBowlTest {

    @Test
    void aPickedUpBowlIsNotEatenFrom() {
        Room room = mock(Room.class);
        InteractionPetFood bowl = bowl();
        Pet pet = hungryPetIn(room);

        new PetEatAction(pet, bowl).run();

        verify(bowl, never()).setExtradata(anyString());
        verify(pet).setTask(PetTasks.FREE);
    }

    @Test
    void aMovedBowlIsNotEatenFrom() {
        Room room = mock(Room.class);
        InteractionPetFood bowl = bowl();
        when(room.getUserItem(21)).thenReturn(bowl);
        Pet pet = hungryPetIn(room);
        PetEatAction eating = new PetEatAction(pet, bowl);
        when(bowl.getX()).thenReturn((short) 6);

        eating.run();

        verify(bowl, never()).setExtradata(anyString());
        verify(pet).setTask(PetTasks.FREE);
    }

    private static InteractionPetFood bowl() {
        InteractionPetFood bowl = mock(InteractionPetFood.class, RETURNS_DEEP_STUBS);
        when(bowl.getId()).thenReturn(21);
        when(bowl.getX()).thenReturn((short) 2);
        when(bowl.getY()).thenReturn((short) 2);
        when(bowl.getExtradata()).thenReturn("0");
        when(bowl.getBaseItem().getStateCount()).thenReturn(5);
        return bowl;
    }

    private static Pet hungryPetIn(Room room) {
        Pet pet = mock(Pet.class, RETURNS_DEEP_STUBS);
        when(pet.getRoom()).thenReturn(room);
        pet.levelHunger = 80;
        return pet;
    }
}
