package polaris.hotel.items.interactions.pets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetData;
import polaris.hotel.pets.PetNameRules;
import polaris.hotel.pets.actions.ActionBreed;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingStartFailedComposer;
import polaris.threading.ThreadPooling;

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
        assertEquals("2", nest.getExtradata());
        org.mockito.Mockito.verifyNoInteractions(owner);
    }

    @Test
    void theOffspringGoesToTheInventoryWhenTheRoomHoldsNoMorePets() {
        assertTrue(offspringPlaced(Room.MAXIMUM_PETS - 1));
        assertFalse(offspringPlaced(Room.MAXIMUM_PETS));
    }

    /** Breeds in a room with {@code pets} pets; whether the offspring was put in the room, not in the inventory. */
    private static boolean offspringPlaced(int pets) {
        Room room = room();
        Int2ObjectOpenHashMap<Pet> current = new Int2ObjectOpenHashMap<>();
        for (int id = 0; id < pets; id++) current.put(id, mock(Pet.class));
        when(room.getCurrentPets()).thenReturn(current);
        User owner = mock(User.class, RETURNS_DEEP_STUBS);
        when(owner.getUserInfo().getId()).thenReturn(20);
        when(owner.getUserInfo().getCurrentRoom()).thenReturn(room);

        InteractionPetBreedingNest nest = nest();
        Item base = mock(Item.class);
        doReturn(base).when(nest).getBaseItem();
        when(base.getName()).thenReturn("nest");
        for (int id : new int[] {1, 2}) {
            Pet parent = petAt(room, 5, 5);
            when(parent.getId()).thenReturn(id);
            when(parent.getUserId()).thenReturn(20);
            when(parent.getPetData()).thenReturn(mock(PetData.class));
            nest.addPet(parent);
        }
        nest.setExtradata("1");

        Pet offspring = mock(Pet.class);
        GameEnvironment environment = mock(GameEnvironment.class, RETURNS_DEEP_STUBS);
        when(environment.getPetManager().createPet(anyInt(), anyInt(), anyString(), any()))
                .thenReturn(offspring);
        ThreadPooling threading = mock(ThreadPooling.class);
        when(threading.run(any(Runnable.class), anyLong())).thenAnswer(call -> {
            call.<Runnable>getArgument(0).run();
            return null;
        });
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<PetNameRules> names = mockStatic(PetNameRules.class)) {
            emulator.when(Emulator::getGameEnvironment).thenReturn(environment);
            emulator.when(Emulator::getThreading).thenReturn(threading);
            nest.breed(owner, "Puppy", 1, 2);
        }

        boolean placed = !mockingDetails(room).getInvocations().stream()
                .filter(call -> call.getMethod().getName().equals("placePet"))
                .toList()
                .isEmpty();
        verify(owner, placed ? never() : times(1)).addPet(offspring);
        return placed;
    }

    @Test
    void theOwnerHearsWhyThePetDoesNotGoToANest() {
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);
        Pet pet = petAt(room, 1, 1);
        when(pet.getUserId()).thenReturn(20);
        PetData data = mock(PetData.class);
        when(data.getName()).thenReturn("Dog");
        when(pet.getPetData()).thenReturn(data);
        User owner = mock(User.class, RETURNS_DEEP_STUBS);
        when(owner.getUserInfo().getId()).thenReturn(20);
        Set<UserItem> nests = new HashSet<>();
        when(room.getRoomSpecialTypes().getItemsOfType(InteractionPetBreedingNest.class))
                .thenReturn(nests);

        assertEquals(PetBreedingStartFailedComposer.NO_NESTS, refusal(pet, owner));

        InteractionPetBreedingNest nest = nest();
        Item base = mock(Item.class);
        doReturn(base).when(nest).getBaseItem();
        when(base.getName()).thenReturn("pet_breeding_cat");
        nests.add(nest);
        assertEquals(PetBreedingStartFailedComposer.NO_SUITABLE_NESTS, refusal(pet, owner));

        when(base.getName()).thenReturn("pet_breeding_dog");
        doReturn(true).when(nest).boxFull();
        assertEquals(PetBreedingStartFailedComposer.NEST_FULL, refusal(pet, owner));

        doReturn(false).when(nest).boxFull();
        when(room.getLayout().getTile((short) 5, (short) 5))
                .thenReturn(new RoomTile((short) 5, (short) 5, (short) 0, RoomTileState.OPEN, true));
        assertEquals(PetBreedingStartFailedComposer.NO_PATH_TO_NEST, refusal(pet, owner));

        nest.petOne = pet;
        assertEquals(PetBreedingStartFailedComposer.ALREADY_IN_NEST, refusal(pet, owner));
    }

    /** The reason of the one notice the owner gets. */
    private static int refusal(Pet pet, User owner) {
        clearInvocations(owner.getClient());
        assertFalse(new ActionBreed().apply(pet, owner, new String[0]));
        ArgumentCaptor<PetBreedingStartFailedComposer> sent =
                ArgumentCaptor.forClass(PetBreedingStartFailedComposer.class);
        verify(owner.getClient()).sendResponse(sent.capture());
        return sent.getValue().getReason();
    }
}
