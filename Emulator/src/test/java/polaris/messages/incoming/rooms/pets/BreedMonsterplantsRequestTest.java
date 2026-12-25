package polaris.messages.incoming.rooms.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.pets.MonsterplantPet;
import polaris.hotel.pets.breeding.MonsterplantBreedingRequests;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.outgoing.rooms.pets.breeding.PetBreedingStartComposer;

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

    @Test
    void anUnansweredRequestTellsBothOwnersOnce() {
        MonsterplantBreedingRequests requests = MonsterplantBreedingRequests.getInstance();
        Room room = mock(Room.class);
        GameClient asker = clientOf(room, 1);
        GameClient asked = clientOf(room, 2);
        MonsterplantBreedingRequests.Request request = requests.ask(1, 911, 912);

        BreedMonsterplantsEvent.expire(room, request, 2);
        BreedMonsterplantsEvent.expire(room, request, 2);

        verify(asker, times(1)).sendResponse(any(PetBreedingStartComposer.class));
        verify(asked, times(1)).sendResponse(any(PetBreedingStartComposer.class));
    }

    @Test
    void acceptingAfterTheAskerLeftBreedsNothing() throws Exception {
        MonsterplantBreedingRequests requests = MonsterplantBreedingRequests.getInstance();
        Room room = mock(Room.class);
        BreedMonsterplantsEvent event = new BreedMonsterplantsEvent();
        event.client = clientOf(room, 2);
        MonsterplantPet mine = plant(922);
        MonsterplantPet theirs = plant(921);
        requests.ask(1, 921, 922);

        java.lang.reflect.Method accept = BreedMonsterplantsEvent.class.getDeclaredMethod(
                "accept", Room.class, MonsterplantPet.class, MonsterplantPet.class);
        accept.setAccessible(true);
        accept.invoke(event, room, mine, theirs);

        verify(theirs, never()).breed(any());
        verify(event.client).sendResponse(any(PetBreedingStartComposer.class));
        assertFalse(BreedMonsterplantsEvent.requestStandsBetween(mine, theirs));
    }

    private static GameClient clientOf(Room room, int userId) {
        GameClient client = mock(GameClient.class);
        User user = mock(User.class);
        when(user.getClient()).thenReturn(client);
        when(client.getUser()).thenReturn(user);
        when(room.getUser(userId)).thenReturn(user);
        return client;
    }
}
