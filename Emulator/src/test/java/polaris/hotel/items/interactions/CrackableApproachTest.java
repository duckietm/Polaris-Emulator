package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;

/** A crackable clicked from afar sends the user to the free tile beside it on their own side. */
class CrackableApproachTest {

    private static RoomTile tile(int x, int y, RoomTileState state) {
        return new RoomTile((short) x, (short) y, (short) 0, state, true);
    }

    @Test
    void theNearestFreeTileOnTheUsersSideIsChosen() {
        // The crackable stands on 5,5 and the user comes from the west (1,5).
        RoomTile west = tile(4, 5, RoomTileState.OPEN);
        RoomTile east = tile(6, 5, RoomTileState.OPEN);
        RoomTile north = tile(5, 4, RoomTileState.OPEN);

        assertSame(
                west, InteractionCrackable.nearestFreeTile(List.of(east, north, west), tile(1, 5, RoomTileState.OPEN)));
    }

    @Test
    void blockedTilesAreSkipped() {
        RoomTile west = tile(4, 5, RoomTileState.BLOCKED);
        RoomTile east = tile(6, 5, RoomTileState.OPEN);

        assertSame(
                east,
                InteractionCrackable.nearestFreeTile(Arrays.asList(null, west, east), tile(1, 5, RoomTileState.OPEN)));
    }

    @Test
    void noFreeTileMeansNoWalk() {
        assertNull(InteractionCrackable.nearestFreeTile(
                List.of(tile(4, 5, RoomTileState.BLOCKED)), tile(1, 5, RoomTileState.OPEN)));
    }
}
