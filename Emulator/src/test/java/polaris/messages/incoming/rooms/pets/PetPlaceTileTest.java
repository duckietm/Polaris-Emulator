package polaris.messages.incoming.rooms.pets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;

/** A pet is never placed on a tile a player, pet or bot stands on. */
class PetPlaceTileTest {

    @Test
    void aTileWithAUnitOnItIsTaken() {
        Room room = mock(Room.class);
        RoomTile tile = new RoomTile((short) 3, (short) 4, (short) 0, RoomTileState.OPEN, true);
        when(room.hasPetsAt(3, 4)).thenReturn(true);

        assertTrue(PetPlaceEvent.isTaken(room, tile));
    }

    @Test
    void anEmptyTileIsFree() {
        Room room = mock(Room.class);
        RoomTile tile = new RoomTile((short) 3, (short) 4, (short) 0, RoomTileState.OPEN, true);

        assertFalse(PetPlaceEvent.isTaken(room, tile));
    }
}
