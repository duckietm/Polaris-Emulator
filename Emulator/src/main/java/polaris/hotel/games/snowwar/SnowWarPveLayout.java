package polaris.hotel.games.snowwar;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import polaris.hotel.games.snowwar.mapping.SnowWarMap;
import polaris.hotel.games.snowwar.mapping.SnowWarTile;

/**
 * Where things go on an arena in the cooperative mode: the snowman in the
 * middle, the tiles bots throw from around it, and the far tiles they enter
 * on. Every arena works without extra data in its definition.
 */
public final class SnowWarPveLayout {
    /** Bots stop this many tiles from the snowman (inside the quick-throw range). */
    static final int ATTACK_RING_MIN = 3;

    static final int ATTACK_RING_MAX = 5;

    private SnowWarPveLayout() {}

    /**
     * The free walkable tile nearest to the middle of the arena whose four
     * neighbours are walkable too, so the snowman never closes a corridor;
     * without such a tile, the nearest free one. {@code null} on an arena
     * without any walkable tile.
     */
    public static SnowWarPoint pickSnowmanTile(SnowWarMap map) {
        SnowWarPoint centre = new SnowWarPoint(map.getSizeX() / 2, map.getSizeY() / 2);
        SnowWarPoint best = null;
        SnowWarPoint bestOpen = null;
        for (int y = 0; y < map.getSizeY(); y++) {
            for (int x = 0; x < map.getSizeX(); x++) {
                if (!isFree(map, x, y)) {
                    continue;
                }
                SnowWarPoint candidate = new SnowWarPoint(x, y);
                if (best == null || candidate.getDistanceSquared(centre) < best.getDistanceSquared(centre)) {
                    best = candidate;
                }
                boolean open = isFree(map, x + 1, y)
                        && isFree(map, x - 1, y)
                        && isFree(map, x, y + 1)
                        && isFree(map, x, y - 1);
                if (open
                        && (bestOpen == null
                                || candidate.getDistanceSquared(centre) < bestOpen.getDistanceSquared(centre))) {
                    bestOpen = candidate;
                }
            }
        }
        return bestOpen != null ? bestOpen : best;
    }

    /** Walkable tiles a bot can throw at the snowman from, nearest first. */
    public static List<SnowWarPoint> attackTiles(SnowWarMap map, SnowWarPoint snowman) {
        List<SnowWarPoint> tiles = new ArrayList<>();
        int min = ATTACK_RING_MIN * ATTACK_RING_MIN;
        int max = ATTACK_RING_MAX * ATTACK_RING_MAX;
        for (int y = snowman.getY() - ATTACK_RING_MAX; y <= snowman.getY() + ATTACK_RING_MAX; y++) {
            for (int x = snowman.getX() - ATTACK_RING_MAX; x <= snowman.getX() + ATTACK_RING_MAX; x++) {
                SnowWarPoint candidate = new SnowWarPoint(x, y);
                int distance = candidate.getDistanceSquared(snowman);
                if (distance >= min && distance <= max && isWalkable(map, x, y)) {
                    tiles.add(candidate);
                }
            }
        }
        tiles.sort(Comparator.comparingInt(tile -> tile.getDistanceSquared(snowman)));
        return tiles;
    }

    /**
     * Walkable tiles bots may enter on: the far half (from the snowman) of all
     * free tiles that nobody stands on, farthest first.
     */
    public static List<SnowWarPoint> spawnTiles(SnowWarMap map, SnowWarPoint snowman, Collection<SnowWarPoint> taken) {
        List<SnowWarPoint> tiles = new ArrayList<>();
        for (int y = 0; y < map.getSizeY(); y++) {
            for (int x = 0; x < map.getSizeX(); x++) {
                SnowWarPoint candidate = new SnowWarPoint(x, y);
                if (isWalkable(map, x, y) && !candidate.equals(snowman) && !taken.contains(candidate)) {
                    tiles.add(candidate);
                }
            }
        }
        tiles.sort(Comparator.comparingInt((SnowWarPoint tile) -> tile.getDistanceSquared(snowman))
                .reversed());
        int keep = Math.max(1, tiles.size() / 2);
        return new ArrayList<>(tiles.subList(0, Math.min(keep, tiles.size())));
    }

    private static boolean isWalkable(SnowWarMap map, int x, int y) {
        SnowWarTile tile = map.getTile(x, y);
        return tile != null && tile.isWalkable();
    }

    /** Walkable and without any furni on it (not even a rug or a snowball pile's pickup tile). */
    private static boolean isFree(SnowWarMap map, int x, int y) {
        SnowWarTile tile = map.getTile(x, y);
        return tile != null && tile.isWalkable() && tile.getItems().isEmpty();
    }
}
