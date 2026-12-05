package polaris.hotel.items.interactions.games.battlebanzai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.InteractionTeleport;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;

/** The Banzai puck rolls five tiles on an even beat and colours the Banzai tiles it lands on, not other furni. */
class BattleBanzaiPuckTest {

    private static final RoomTile TILE = new RoomTile((short) 3, (short) 3, (short) 0, RoomTileState.OPEN, true);

    @Test
    void aKickRollsFiveTilesOnAnEvenBeat() {
        InteractionBattleBanzaiPuck puck =
                mock(InteractionBattleBanzaiPuck.class, org.mockito.Answers.CALLS_REAL_METHODS);

        assertEquals(5, puck.getWalkOnVelocity(null, null));
        assertEquals(5, puck.getDragVelocity(null, null));
        assertEquals(150, puck.getNextRollDelay(1, 5));
        assertEquals(150, puck.getNextRollDelay(4, 5));
        assertTrue(puck.kicksWhenWalkedThrough());
    }

    @Test
    void theBanzaiTileUnderOtherFurniIsTheOneColoured() {
        Room room = mock(Room.class);
        InteractionBattleBanzaiTile banzaiTile = mock(InteractionBattleBanzaiTile.class);
        when(room.getItemsAt(TILE))
                .thenReturn(new LinkedHashSet<>(List.of(mock(InteractionTeleport.class), banzaiTile)));

        assertSame(banzaiTile, InteractionBattleBanzaiPuck.banzaiTileAt(room, TILE));
    }

    @Test
    void otherFurniAreNeverWalkedOnForTheKicker() {
        Room room = mock(Room.class);
        when(room.getItemsAt(TILE)).thenReturn(new LinkedHashSet<>(List.of(mock(InteractionTeleport.class))));

        assertNull(InteractionBattleBanzaiPuck.banzaiTileAt(room, TILE));
    }
}
