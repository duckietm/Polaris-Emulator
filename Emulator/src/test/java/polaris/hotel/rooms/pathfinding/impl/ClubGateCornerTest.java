package polaris.hotel.rooms.pathfinding.impl;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionClubGate;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;

/** A diagonal step may not cut past the corner of a gate that turns the unit away (the HC gate). */
// The deprecated pathfinder types are still the ones the room uses.
@SuppressWarnings("deprecation")
class ClubGateCornerTest {

    private static final RoomTile GATE_TILE = new RoomTile((short) 2, (short) 2, (short) 0, RoomTileState.OPEN, true);

    private static PathfinderContext context(Room room) {
        return new PathfinderContext(room, null, null, mock(RoomUnit.class), false, true, null, false, new HashMap<>());
    }

    private static Room roomWithGate(boolean admits) {
        Room room = mock(Room.class);
        InteractionClubGate gate = mock(InteractionClubGate.class);
        when(gate.canWalkOn(any(), any(), any())).thenReturn(admits);
        when(room.getTopItemAt(2, 2)).thenReturn(gate);
        return room;
    }

    @Test
    void aGateThatRefusesTheUnitBlocksItsCorner() {
        assertTrue(AdjacentTileFinder.blocksCorner(context(roomWithGate(false)), GATE_TILE));
    }

    @Test
    void aMemberStillPassesTheCorner() {
        assertFalse(AdjacentTileFinder.blocksCorner(context(roomWithGate(true)), GATE_TILE));
    }

    @Test
    void anOpenTileWithoutAGateIsNoCorner() {
        assertFalse(AdjacentTileFinder.blocksCorner(context(mock(Room.class)), GATE_TILE));
    }

    @Test
    void aBlockedTileIsACorner() {
        RoomTile wall = new RoomTile((short) 2, (short) 2, (short) 0, RoomTileState.BLOCKED, true);

        assertTrue(AdjacentTileFinder.blocksCorner(context(mock(Room.class)), wall));
    }
}
