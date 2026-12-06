package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

import org.junit.jupiter.api.Test;

/** A door outside the map used to leave the room without a door tile, so every entry had nowhere to stand. */
class RoomLayoutDoorOffMapTest {

    private static RoomLayout parse(String heightmap, int doorX, int doorY) {
        RoomLayout layout = mock(RoomLayout.class, CALLS_REAL_METHODS);
        layout.setHeightmap(heightmap);
        layout.setDoorX((short) doorX);
        layout.setDoorY((short) doorY);
        layout.parse();
        return layout;
    }

    @Test
    void aDoorOffTheMapMovesToTheFirstOpenTile() {
        RoomLayout layout = parse("xxx\rx00\rx00", 9, 9);

        assertNotNull(layout.getDoorTile());
        assertEquals(1, layout.getDoorX());
        assertEquals(1, layout.getDoorY());
    }

    @Test
    void aDoorOnTheMapStaysWhereItIs() {
        RoomLayout layout = parse("xxx\r000\rx00", 0, 1);

        assertSame(layout.getTile((short) 0, (short) 1), layout.getDoorTile());
        assertEquals(0, layout.getDoorX());
    }
}
