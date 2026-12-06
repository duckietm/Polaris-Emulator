package polaris.hotel.wired.core;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.Item;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/**
 * An @altitude write outside a wired move box (the creator tools' inspection) moves the furni through the wired lift,
 * which takes the users standing on it along, instead of placing it and leaving them to snap to the tile update.
 */
class WiredAltitudeWriteLiftTest {

    private final Room room = mock(Room.class);
    private final RoomLayout layout = mock(RoomLayout.class);
    private final UserItem item = mock(UserItem.class);
    private final RoomTile tile = new RoomTile((short) 4, (short) 8, (short) 0, RoomTileState.OPEN, true);

    WiredAltitudeWriteLiftTest() {
        Item base = mock(Item.class);
        when(base.getType()).thenReturn(FurnitureType.FLOOR);
        when(base.getWidth()).thenReturn(1);
        when(base.getLength()).thenReturn(1);
        when(item.getBaseItem()).thenReturn(base);
        when(item.getX()).thenReturn((short) 4);
        when(item.getY()).thenReturn((short) 8);
        when(item.getRotation()).thenReturn(0);
        when(item.getZ()).thenReturn(0.5);
        when(room.getLayout()).thenReturn(layout);
        when(room.getRoomUnits()).thenReturn(new LinkedHashSet<RoomUnit>());
        when(layout.getTile(anyShort(), anyShort())).thenReturn(tile);
        when(layout.getTilesAt(any(), anyInt(), anyInt(), anyInt())).thenReturn(Set.of(tile));
        when(room.moveFurniTo(
                        any(UserItem.class),
                        any(RoomTile.class),
                        anyInt(),
                        anyDouble(),
                        any(User.class),
                        anyBoolean(),
                        anyBoolean()))
                .thenReturn(FurnitureMovementError.NONE);
    }

    private static short anyShort() {
        return org.mockito.ArgumentMatchers.anyShort();
    }

    @Test
    void onlyAHeightChangeIsAnAltitudeWrite() {
        assertTrue(WiredInternalVariableSupport.isAltitudeOnly(item, 4, 8, 0, 4.0));
        assertFalse(WiredInternalVariableSupport.isAltitudeOnly(item, 4, 8, 0, 0.5));
        assertFalse(WiredInternalVariableSupport.isAltitudeOnly(item, 5, 8, 0, 4.0));
        assertFalse(WiredInternalVariableSupport.isAltitudeOnly(item, 4, 8, 2, 4.0));
    }

    @Test
    void anAltitudeWriteGoesThroughTheWiredLift() {
        WiredInternalVariableSupport.writeFurniValue(room, item, "@altitude", 400);

        // The lift places the furni without its own update and animates it (and its users) itself.
        verify(room).moveFurniTo(eq(item), eq(tile), eq(0), eq(4.0), any(), eq(false), eq(false));
        verify(room, never()).moveFurniTo(eq(item), eq(tile), eq(0), eq(4.0), any(), eq(true), eq(true));
    }

    @Test
    void anAltitudeWriteFromABoxGoesThroughTheWiredLiftToo() {
        try (var scope =
                WiredInternalVariableSupport.beginWiredFurniMove(mock(UserItem.class), mock(WiredContext.class))) {
            WiredInternalVariableSupport.writeFurniValue(room, item, "@altitude", 400);
        }

        // Animated by the box's stack (or at 500 ms), not placed with an instant update of its own.
        verify(room).moveFurniTo(eq(item), eq(tile), eq(0), eq(4.0), any(), eq(false), eq(false));
        verify(room, never()).moveFurniTo(eq(item), eq(tile), eq(0), eq(4.0), any(), eq(true), anyBoolean());
    }

    @Test
    void aPositionWriteStillPlacesTheFurniDirectly() {
        WiredInternalVariableSupport.writeFurniValue(room, item, "@position_x", 5);

        verify(room).moveFurniTo(eq(item), eq(tile), eq(0), eq(0.5), any(), eq(true), eq(true));
    }

    @Test
    void theInspectionsHeightChangeLiftsTheUnitsOnTheFurni() throws Exception {
        // The creator tools' inspection sends @altitude as a furni position update on the furni's own tile.
        String handler = Files.readString(
                Path.of("src/main/java/polaris/messages/incoming/rooms/items/UpdateFurniturePositionEvent.java"));

        assertTrue(handler.contains(
                "if (tile == oldTile && rotation == item.getRotation() && Double.compare(z, oldZ) != 0) {"));
        assertTrue(handler.contains("room, null, item, tile, rotation, z, this.client.getUser(), false, null);"));
    }
}
