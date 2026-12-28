package polaris.hotel.wired.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import polaris.hotel.items.interactions.wired.extra.WiredExtraTextOutputVariable;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUserRotation;
import polaris.hotel.rooms.RoomWiredInternalVariables;

/** A built-in variable in a text shows the name of its value in the textual display, and the number otherwise. */
class WiredBuiltInNamesInTextTest {
    private final Room room = mock(Room.class);
    private final RoomUnit unit = mock(RoomUnit.class);
    private final WiredExtraTextOutputVariable output = mock(WiredExtraTextOutputVariable.class);

    private String shown(String key, int display) {
        when(this.output.getVariableToken()).thenReturn("internal:" + key);
        when(this.output.getDisplayType(this.room)).thenReturn(display);
        return WiredTextPlaceholderUtil.resolveUserVariableValue(this.room, this.unit, this.output);
    }

    @Test
    void aDirectionIsNamed() {
        when(this.unit.getBodyRotation()).thenReturn(RoomUserRotation.EAST);
        assertEquals("E", this.shown("@direction", WiredExtraTextOutputVariable.DISPLAY_TEXTUAL));
        assertEquals("2", this.shown("@direction", WiredExtraTextOutputVariable.DISPLAY_NUMERIC));
        assertTrue(RoomWiredInternalVariables.namesValues(1, "@direction"));
        assertTrue(RoomWiredInternalVariables.namesValues(1, "@team_color"));
        assertEquals("Friday", RoomWiredInternalVariables.nameOf(-10, "@current_time.day_of_week", 5));
    }

    @Test
    void valuesWithoutANameStayNumbers() {
        assertNull(RoomWiredInternalVariables.nameOf(1, "@direction", 99));
        assertNull(RoomWiredInternalVariables.nameOf(0, "@position", 5));
        assertFalse(RoomWiredInternalVariables.namesValues(0, "@position"));
        assertFalse(RoomWiredInternalVariables.namesValues(1, "@no_such_variable"));
    }
}
