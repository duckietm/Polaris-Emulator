package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import org.junit.jupiter.api.Test;

/** Rooms that never saved a dimmer shared the same three presets, so one room's colour showed up in the others. */
class RoomMoodlightDefaultsTest {
    @Test
    void everyRoomGetsItsOwnPresets() {
        var one = RoomMoodlightData.defaults();
        var two = RoomMoodlightData.defaults();

        one.get(1).setColor("#FF0000");

        assertEquals(3, two.size());
        assertNotSame(one.get(1), two.get(1));
        assertEquals("#000000", two.get(1).getColor());
        assertEquals(3, two.get(3).getId());
    }
}
