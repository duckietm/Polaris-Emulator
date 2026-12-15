package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionJukeBox;
import polaris.hotel.items.interactions.InteractionMoodLight;
import polaris.hotel.users.UserItem;

/** A room holds one dimmer and one jukebox, whichever way the furni comes in. */
class RoomOnePerRoomLimitTest {

    private static <T extends UserItem> T item(Class<T> type, int id) {
        T item = mock(type);
        when(item.getId()).thenReturn(id);
        return item;
    }

    @Test
    void aSecondDimmerOrJukeboxIsRefused() {
        UserItem dimmer = item(InteractionMoodLight.class, 1);
        UserItem jukebox = item(InteractionJukeBox.class, 2);
        RoomSpecialTypes types = mock(RoomSpecialTypes.class);
        when(types.getItemsOfType(InteractionMoodLight.class)).thenReturn(Set.of(dimmer));
        when(types.getItemsOfType(InteractionJukeBox.class)).thenReturn(Set.of(jukebox));

        assertEquals(
                FurnitureMovementError.MAX_DIMMERS,
                RoomItemPlacementService.onePerRoomLimit(types, item(InteractionMoodLight.class, 3)));
        assertEquals(
                FurnitureMovementError.MAX_SOUNDFURNI,
                RoomItemPlacementService.onePerRoomLimit(types, item(InteractionJukeBox.class, 4)));
    }

    @Test
    void theFirstOneTheSameOneAndOtherFurniArePlaced() {
        UserItem dimmer = item(InteractionMoodLight.class, 1);
        RoomSpecialTypes types = mock(RoomSpecialTypes.class);
        when(types.getItemsOfType(InteractionMoodLight.class)).thenReturn(Set.of(dimmer));
        when(types.getItemsOfType(InteractionJukeBox.class)).thenReturn(Set.of());

        assertEquals(
                FurnitureMovementError.NONE,
                RoomItemPlacementService.onePerRoomLimit(types, item(InteractionMoodLight.class, 1)));
        assertEquals(
                FurnitureMovementError.NONE,
                RoomItemPlacementService.onePerRoomLimit(types, item(InteractionJukeBox.class, 4)));
        assertEquals(
                FurnitureMovementError.NONE, RoomItemPlacementService.onePerRoomLimit(types, mock(UserItem.class)));
        assertEquals(FurnitureMovementError.NONE, RoomItemPlacementService.onePerRoomLimit(null, mock(UserItem.class)));
    }
}
