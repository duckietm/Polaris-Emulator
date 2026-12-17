package polaris.hotel.items.interactions.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.Item;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.actions.ActionBreed;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;

/** Only a pet's owner sends it to breed, and a nest lets go of a parent that is no longer at it. */
class PetBreedingNestOwnershipTest {
    private static final int ROOM_ID = 7;

    private static InteractionPetBreedingNest nest() {
        InteractionPetBreedingNest nest = spy(new InteractionPetBreedingNest(1, 1, mock(Item.class), "0", 0, 0));
        doReturn(ROOM_ID).when(nest).getRoomId();
        doReturn((short) 5).when(nest).getX();
        doReturn((short) 5).when(nest).getY();
        return nest;
    }

    private static Pet petAt(Room room, int x, int y) {
        Pet pet = mock(Pet.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(pet.getRoomUnit()).thenReturn(unit);
        when(pet.getRoom()).thenReturn(room);
        when(room.getPet(unit)).thenReturn(pet);
        when(unit.getCurrentLocation())
                .thenReturn(new RoomTile((short) x, (short) y, (short) 0, RoomTileState.OPEN, true));
        return pet;
    }

    private static Room room() {
        Room room = mock(Room.class);
        when(room.getId()).thenReturn(ROOM_ID);
        return room;
    }

    @Test
    void aVisitorCannotSendSomeoneElsesPetToBreed() {
        Pet pet = mock(Pet.class);
        when(pet.getUserId()).thenReturn(10);
        User visitor = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(visitor.getUserInfo()).thenReturn(info);
        when(info.getId()).thenReturn(20);

        assertFalse(new ActionBreed().apply(pet, visitor, new String[0]));
        verify(pet, never()).getRoom();
    }

    @Test
    void parentsAtTheNestKeepItFull() {
        Room room = room();
        InteractionPetBreedingNest nest = nest();
        assertTrue(nest.addPet(petAt(room, 5, 5)));
        assertTrue(nest.addPet(petAt(room, 4, 5))); // still stepping on

        assertTrue(nest.boxFull());
    }

    @Test
    void aParentThatWasPickedUpOrMovedFreesItsPlace() {
        Room room = room();
        InteractionPetBreedingNest nest = nest();
        Pet stays = petAt(room, 5, 5);
        Pet moved = petAt(room, 5, 5);
        nest.addPet(stays);
        nest.addPet(moved);

        RoomTile far = new RoomTile((short) 1, (short) 1, (short) 0, RoomTileState.OPEN, true);
        when(moved.getRoomUnit().getCurrentLocation()).thenReturn(far);
        assertFalse(nest.boxFull());

        Pet pickedUp = petAt(room, 5, 5);
        nest.addPet(pickedUp);
        assertTrue(nest.boxFull());
        when(pickedUp.getRoom()).thenReturn(null);
        assertFalse(nest.boxFull());
    }

    @Test
    void stoppingAfterBreedingStartedLeavesTheDeletedNestAsItIs() throws Exception {
        InteractionPetBreedingNest nest = nest();
        java.lang.reflect.Field breeding = InteractionPetBreedingNest.class.getDeclaredField("breeding");
        breeding.setAccessible(true);
        ((java.util.concurrent.atomic.AtomicBoolean) breeding.get(nest)).set(true);
        nest.setExtradata("2");
        User owner = mock(User.class);

        nest.stopBreeding(owner);

        // Back at "0" the owner could pick up a nest whose row was already deleted.
        org.junit.jupiter.api.Assertions.assertEquals("2", nest.getExtradata());
        org.mockito.Mockito.verifyNoInteractions(owner);
    }
}
