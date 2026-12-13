package polaris.hotel.games.snowwar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import polaris.hotel.games.snowwar.mapping.SnowWarItem;
import polaris.hotel.games.snowwar.mapping.SnowWarMap;

class SnowWarPveLayoutTest {

    private static SnowWarMap open(int size, List<SnowWarItem> items) {
        return new SnowWarMap(1, Collections.nCopies(size, "0".repeat(size)), items, List.of(), List.of());
    }

    @Test
    void theSnowmanStandsInTheMiddleOfAnOpenArena() {
        assertEquals(new SnowWarPoint(10, 10), SnowWarPveLayout.pickSnowmanTile(open(20, List.of())));
    }

    @Test
    void theSnowmanAvoidsFurniAndTilesThatWouldCloseAPath() {
        // Furni on the middle tile and on the tile right of it.
        SnowWarMap map =
                open(20, List.of(new SnowWarItem("rug", 10, 10, 0, 0, 0), new SnowWarItem("rug", 11, 10, 0, 0, 0)));
        SnowWarPoint tile = SnowWarPveLayout.pickSnowmanTile(map);

        assertFalse(tile.equals(new SnowWarPoint(10, 10)));
        assertTrue(map.getTile(tile).getItems().isEmpty());
        for (int[] step : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            assertTrue(map.getTile(tile.add(step[0], step[1])).getItems().isEmpty(), "open on all four sides");
        }
    }

    @Test
    void anArenaWithoutWalkableTilesHasNoSnowman() {
        SnowWarMap map = new SnowWarMap(1, Collections.nCopies(4, "xxxx"), List.of(), List.of(), List.of());
        assertNull(SnowWarPveLayout.pickSnowmanTile(map));
    }

    @Test
    void botsThrowFromARingAroundTheSnowman() {
        SnowWarPoint snowman = new SnowWarPoint(10, 10);
        List<SnowWarPoint> tiles = SnowWarPveLayout.attackTiles(open(20, List.of()), snowman);

        assertFalse(tiles.isEmpty());
        for (SnowWarPoint tile : tiles) {
            int distance = tile.getDistanceSquared(snowman);
            assertTrue(distance >= 9 && distance <= 25, tile + " is 3 to 5 tiles away");
            // Inside the quick-throw range, in world units.
            assertTrue(Math.sqrt(distance) * SnowWarConstants.TILE_SIZE <= SnowWarConstants.QUICK_THROW_MAX_RANGE);
        }
    }

    @Test
    void botsEnterFarFromTheSnowmanOnTilesNobodyStandsOn() {
        SnowWarPoint snowman = new SnowWarPoint(10, 10);
        List<SnowWarPoint> taken = new ArrayList<>(List.of(new SnowWarPoint(0, 0)));
        List<SnowWarPoint> tiles = SnowWarPveLayout.spawnTiles(open(20, List.of()), snowman, taken);

        assertFalse(tiles.contains(new SnowWarPoint(0, 0)), "taken by a player");
        assertFalse(tiles.contains(snowman));
        // Farthest first, and only the far half of the arena.
        assertEquals(
                new SnowWarPoint(19, 0).getDistanceSquared(snowman),
                tiles.getFirst().getDistanceSquared(snowman));
        assertEquals((20 * 20 - 2) / 2, tiles.size());
        for (SnowWarPoint tile : tiles) {
            assertTrue(tile.getDistanceSquared(snowman) > 25, tile + " is outside the ring bots throw from");
        }
    }
}
