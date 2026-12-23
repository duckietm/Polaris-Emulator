package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;

/**
 * Where a user or pet walks to reach furni: the nearest free tile of the first target furni a path leads to. A furni
 * one can stand, sit or lie on is reached on its own tiles, any other next to it.
 */
public final class WiredWalkTargets {
    private WiredWalkTargets() {}

    /** The tile the unit walks to, or null when no target furni can be reached. */
    public static RoomTile reachableTile(Room room, RoomUnit unit, List<UserItem> targets) {
        if (room == null || unit == null || targets == null || room.getLayout() == null) return null;
        RoomTile from = unit.getCurrentLocation();
        if (from == null) return null;
        for (UserItem target : targets) {
            for (RoomTile tile : candidates(room, unit, target)) {
                if (tile.equals(from) || reachable(room, unit, from, tile)) return tile;
            }
        }
        return null;
    }

    /** As {@link #reachableTile}, of a random one of the furni a path leads to. */
    public static RoomTile randomReachableTile(Room room, RoomUnit unit, List<UserItem> targets) {
        return targets == null ? null : reachableTile(room, unit, WiredRandomPicks.deal(targets, targets.size()));
    }

    /** The free tiles of (or around) the furni, nearest to the unit first. */
    static List<RoomTile> candidates(Room room, RoomUnit unit, UserItem item) {
        RoomLayout layout = room.getLayout();
        if (item == null || item.getBaseItem() == null || layout == null) return List.of();
        RoomTile base = layout.getTile(item.getX(), item.getY());
        if (base == null) return List.of();
        Set<RoomTile> footprint = layout.getTilesAt(
                base, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), item.getRotation());
        if (footprint == null || footprint.isEmpty()) footprint = Set.of(base);

        Set<RoomTile> tiles = new LinkedHashSet<>();
        for (RoomTile tile : footprint) {
            if (room.canSitOrLayAt(tile.x, tile.y) || room.tileWalkable(tile)) tiles.add(tile);
        }
        if (tiles.isEmpty()) {
            for (RoomTile tile : footprint) {
                for (RoomTile around : layout.getTilesAround(tile)) {
                    if (around != null && !footprint.contains(around)) tiles.add(around);
                }
            }
        }

        List<RoomTile> free = new ArrayList<>();
        for (RoomTile tile : tiles) {
            if (tile.state == RoomTileState.INVALID || tile.state == RoomTileState.BLOCKED) continue;
            if (!room.tileWalkable(tile) && !room.canSitOrLayAt(tile.x, tile.y)) continue;
            boolean taken = false;
            for (RoomUnit other : room.getRoomUnitsAt(tile)) {
                if (other != null && other != unit) taken = true;
            }
            if (!taken) free.add(tile);
        }
        RoomTile from = unit.getCurrentLocation();
        if (from != null) free.sort(Comparator.comparingDouble(from::distance));
        return free;
    }

    private static boolean reachable(Room room, RoomUnit unit, RoomTile from, RoomTile to) {
        if (room.getLayout().getPathfinder() == null) return false;
        Deque<RoomTile> path = room.getLayout().getPathfinder().findPath(from, to, to, unit);
        return path != null && !path.isEmpty();
    }
}
