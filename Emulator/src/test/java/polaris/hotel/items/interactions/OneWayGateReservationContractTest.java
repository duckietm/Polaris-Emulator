package polaris.hotel.items.interactions;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.interfaces.ConditionalGate;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;

/**
 * An open one-way gate made its tile walkable for everyone, so a second user could walk through it from the wrong side
 * while the first one passed. The open gate is reserved for the unit that opened it.
 */
class OneWayGateReservationContractTest {

    @Test
    void theGateOpensOnlyWithAWayOutBehindIt() {
        Room room = mock(Room.class);
        RoomUnit unit = mock(RoomUnit.class);
        RoomTile open = new RoomTile((short) 1, (short) 1, (short) 0, RoomTileState.OPEN, true);
        RoomTile blocked = new RoomTile((short) 1, (short) 1, (short) 0, RoomTileState.BLOCKED, true);

        assertTrue(InteractionOneWayGate.mayLeaveTo(room, unit, open));
        assertFalse(InteractionOneWayGate.mayLeaveTo(room, unit, blocked));
        assertFalse(InteractionOneWayGate.mayLeaveTo(room, unit, null));
        when(unit.canOverrideTile(blocked)).thenReturn(true);
        assertTrue(InteractionOneWayGate.mayLeaveTo(room, unit, blocked));
        RoomUnit other = mock(RoomUnit.class);
        when(other.getCurrentLocation()).thenReturn(open);
        open.addUnit(other);
        assertFalse(InteractionOneWayGate.mayLeaveTo(room, unit, open), "someone stands there");
        when(room.isAllowWalkthrough()).thenReturn(true);
        assertTrue(InteractionOneWayGate.mayLeaveTo(room, unit, open));
    }

    @Test
    void theGateStopsOtherUnitsLikeAConditionalGate() throws Exception {
        assertTrue(ConditionalGate.class.isAssignableFrom(InteractionOneWayGate.class));

        String gate =
                Files.readString(Path.of("src/main/java/polaris/hotel/items/interactions/InteractionOneWayGate.java"));

        assertTrue(gate.contains("if (passing != null && roomUnit != passing) {"));
        int reserve = gate.indexOf("this.passingUnit = unit;");
        assertTrue(reserve > 0 && reserve < gate.indexOf("walkable = true;", reserve));
        assertTrue(gate.indexOf("this.passingUnit = null;", gate.indexOf("onFail.add(")) > 0);
        assertTrue(gate.indexOf("this.passingUnit = null;", gate.indexOf("private void refresh(Room room)")) > 0);
    }
}
