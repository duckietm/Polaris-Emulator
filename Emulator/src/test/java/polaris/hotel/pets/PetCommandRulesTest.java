package polaris.hotel.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;

/** Every visitor may command a pet, until the hotel keeps that for the owner. */
class PetCommandRulesTest {
    private static User user(int id) {
        User user = mock(User.class, RETURNS_DEEP_STUBS);
        when(user.getUserInfo().getId()).thenReturn(id);
        return user;
    }

    @Test
    void onlyTheSettingKeepsVisitorsAway() {
        Pet pet = mock(Pet.class);
        when(pet.getUserId()).thenReturn(1);
        User owner = user(1);
        User visitor = user(2);
        ConfigurationManager configuration = mock(ConfigurationManager.class);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            assertTrue(PetCommandRules.mayCommand(pet, visitor));

            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            assertTrue(PetCommandRules.mayCommand(pet, visitor));

            when(configuration.getBoolean(PetCommandRules.SETTING, false)).thenReturn(true);
            assertFalse(PetCommandRules.mayCommand(pet, visitor));
            assertTrue(PetCommandRules.mayCommand(pet, owner));
        }
    }

    @Test
    void withTheSettingOnAPetTurnsToWhoSaysItsName() {
        ConfigurationManager configuration = mock(ConfigurationManager.class);
        RoomUnit unit = mock(RoomUnit.class);
        Pet pet = mock(Pet.class);
        when(pet.getName()).thenReturn("Rex");
        when(pet.getRoomUnit()).thenReturn(unit);
        Room room = mock(Room.class, RETURNS_DEEP_STUBS);
        when(room.getCurrentPets().values()).thenReturn(new ObjectArrayList<>(List.of(pet)));
        RoomTile tile = mock(RoomTile.class);
        User visitor = user(2);
        when(visitor.getUserInfo().getCurrentRoom()).thenReturn(room);
        when(visitor.getRoomUnit().getCurrentLocation()).thenReturn(tile);

        try (MockedStatic<WiredPlatform> platform = mockStatic(WiredPlatform.class)) {
            platform.when(WiredPlatform::configuration).thenReturn(configuration);
            PetCommandRules.hearName(visitor, "rex");
            verify(unit, never()).lookAtPoint(tile);

            when(configuration.getBoolean(PetCommandRules.SETTING, false)).thenReturn(true);
            PetCommandRules.hearName(visitor, "Max");
            verify(unit, never()).lookAtPoint(tile);
            PetCommandRules.hearName(visitor, "rex");
            verify(unit).lookAtPoint(tile);
        }
    }
}
