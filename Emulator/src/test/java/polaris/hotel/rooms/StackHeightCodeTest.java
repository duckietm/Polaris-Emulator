package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class StackHeightCodeTest {
    @Test
    void sendsHeightsUpToTheEightyAStackMayReach() {
        short code = StackHeightCode.encode(80, false);

        assertEquals(80 * 256, code);
        assertEquals(80.0, StackHeightCode.height(code));
        assertFalse(StackHeightCode.blocked(code));
    }

    @Test
    void marksABlockedTileWithBitFifteen() {
        short code = StackHeightCode.encode(0, true);

        assertEquals((short) 0x8000, code);
        assertTrue(StackHeightCode.blocked(code));
        assertEquals(0.0, StackHeightCode.height(code));
    }

    @Test
    void neverSendsABlockedTileAsNoTile() {
        short code = StackHeightCode.encode(200, true);

        assertNotEquals(StackHeightCode.NO_TILE, code);
        assertTrue(StackHeightCode.blocked(code));
    }

    @Test
    void truncatesLikeTheClientAndKeepsNegativeHeightsAtTheFloor() {
        assertEquals(524, StackHeightCode.encode(2.05, false));
        assertEquals(0, StackHeightCode.encode(-3, false));
    }

    @Test
    void anInvalidTileIsNoTileAndAFreeTileItsStackHeight() {
        RoomTile invalid = new RoomTile((short) 0, (short) 0, (short) 0, RoomTileState.INVALID, false);
        RoomTile open = new RoomTile((short) 1, (short) 1, (short) 0, RoomTileState.OPEN, true);
        open.setStackHeight(70.5);

        assertEquals(StackHeightCode.NO_TILE, invalid.relativeHeight());
        assertEquals(70.5, StackHeightCode.height(open.relativeHeight()));
        assertFalse(StackHeightCode.blocked(open.relativeHeight()));
    }
}
