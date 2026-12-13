package polaris.hotel.items.interactions.pets;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.items.Item;
import polaris.hotel.pets.Pet;
import polaris.hotel.pets.PetData;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitStatus;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.wired.core.WiredManager;
import polaris.threading.ThreadPooling;

class InteractionPetTrampolineTest {

    @Test
    void theJumpEndsAfterTheDelay() throws Exception {
        Item base = mock(Item.class);
        when(base.getClothingOnWalk()).thenReturn("");
        InteractionPetTrampoline trampoline = spy(new InteractionPetTrampoline(1, 1, base, "0", 0, 0));
        RoomTile tile = mock(RoomTile.class);
        doReturn(List.of(tile)).when(trampoline).getOccupyingTiles(any());

        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        when(unit.getRoomUnitType()).thenReturn(RoomUnitType.PET);
        when(unit.getGoal()).thenReturn(tile);
        Pet pet = mock(Pet.class);
        PetData petData = mock(PetData.class);
        when(pet.getPetData()).thenReturn(petData);
        when(petData.haveToyItem(base)).thenReturn(true);
        when(pet.getEnergy()).thenReturn(100);
        when(pet.getRoomUnit()).thenReturn(unit);
        when(pet.getRoom()).thenReturn(room);
        when(room.getPet(unit)).thenReturn(pet);

        ThreadPooling threading = mock(ThreadPooling.class);
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
                MockedStatic<WiredManager> ignored = mockStatic(WiredManager.class)) {
            emulator.when(Emulator::getThreading).thenReturn(threading);

            trampoline.onWalkOn(unit, room, new Object[0]);

            verify(unit).setStatus(RoomUnitStatus.JUMP, "");
            ArgumentCaptor<Runnable> landing = ArgumentCaptor.forClass(Runnable.class);
            verify(threading).run(landing.capture(), eq(4000L));
            landing.getValue().run();
        }

        verify(unit).removeStatus(RoomUnitStatus.JUMP);
    }
}
