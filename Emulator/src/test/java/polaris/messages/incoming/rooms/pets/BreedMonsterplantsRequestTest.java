package polaris.messages.incoming.rooms.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.breeding.MonsterplantBreedingRequests;

/** The answer to a breeding request is recognised from either plant, and only for the two plants of the request. */
class BreedMonsterplantsRequestTest {

    private static MonsterplantPet plant(int id) {
        MonsterplantPet plant = mock(MonsterplantPet.class);
        when(plant.getId()).thenReturn(id);
        return plant;
    }

    @Test
    void anOpenRequestStandsBetweenItsTwoPlants() {
        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class)) {
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_000);
            MonsterplantBreedingRequests requests = MonsterplantBreedingRequests.getInstance();
            MonsterplantPet asker = plant(901);
            MonsterplantPet asked = plant(902);
            requests.open(1, asker.getId(), asked.getId());
            try {
                assertTrue(BreedMonsterplantsEvent.requestStandsBetween(asker, asked));
                assertTrue(BreedMonsterplantsEvent.requestStandsBetween(asked, asker));
                assertFalse(BreedMonsterplantsEvent.requestStandsBetween(asked, plant(903)));
            } finally {
                requests.close(asked.getId());
            }
            assertFalse(BreedMonsterplantsEvent.requestStandsBetween(asker, asked));
        }
    }
}
