package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.FurnitureMovementError;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomLayout;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomTileState;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredMoveCarryHelper;
import polaris.hotel.wired.core.WiredSourceUtil;

/**
 * wf_act_move_furni_towards (AIR action 81): each run moves each furni of the first selection up to int param 1 tiles
 * (1-100) along a path towards the nearest target, stopping next to it. The target is the users of the user selection
 * (int param 0 = 1) or the furni of the second selection (0). The path follows the normal furni moving rules, diagonals
 * included; furni with no path stay. Legacy code 165.
 */
public class WiredEffectMoveFurniTowardsTarget extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 165;
    static final String INVALID_DISTANCE = "wiredfurni.error.move_towards.distance";
    static final int TARGET_FURNI = 0;
    static final int TARGET_USERS = 1;
    static final int MAX_TILES = 100;
    /** At most this many tiles are searched per furni and run. */
    static final int SEARCH_LIMIT = 4096;

    public WiredEffectMoveFurniTowardsTarget(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectMoveFurniTowardsTarget(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(
                new int[] {0, 1},
                new int[] {WiredSourceUtil.SOURCE_SELECTED, WiredSourceUtil.SOURCE_SELECTED},
                new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        int kind = WiredOfficialBoxState.sentInt(settings, 0);
        int tiles = WiredOfficialBoxState.sentInt(settings, 1);
        if ((kind != TARGET_FURNI && kind != TARGET_USERS) || tiles < 1 || tiles > MAX_TILES) {
            throw new WiredSaveRefusedException(INVALID_DISTANCE);
        }
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.CHASE;
    }

    @Override
    protected long requiredCooldown() {
        return COOLDOWN_MOVEMENT;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null || room.getLayout() == null) return;
        WiredOfficialBoxState state = this.state();
        List<UserItem> moving = state.floorItems(ctx, 0);
        if (moving.isEmpty()) return;

        boolean users = state.intParam(0) == TARGET_USERS;
        List<UserItem> targetFurni = users ? List.of() : state.floorItems(ctx, 1);
        List<RoomUnit> targetUnits = users ? state.users(ctx, 0) : List.of();
        int steps = Math.max(1, Math.min(MAX_TILES, state.intParam(1)));

        for (UserItem item : moving) {
            Set<RoomTile> goals = new HashSet<>();
            Set<RoomTile> occupied = new HashSet<>();
            for (UserItem target : targetFurni) {
                if (target == item) continue;
                Set<RoomTile> footprint = footprint(room, target);
                occupied.addAll(footprint);
                for (RoomTile tile : footprint) goals.addAll(room.getLayout().getTilesAround(tile));
            }
            for (RoomUnit unit : targetUnits) {
                RoomTile tile = unit.getCurrentLocation();
                if (tile == null) continue;
                occupied.add(tile);
                goals.addAll(room.getLayout().getTilesAround(tile));
            }
            goals.removeAll(occupied);
            if (goals.isEmpty()) continue;

            List<RoomTile> path = this.pathTowards(room, item, goals, occupied, ctx);
            if (path.isEmpty()) continue;
            RoomTile destination = path.get(Math.min(steps, path.size()) - 1);
            WiredMoveCarryHelper.moveFurni(room, this, item, destination, item.getRotation(), null, false, ctx);
        }
    }

    /** The tiles from the furni (excluded) to the nearest goal (included), or empty when it is there or has no path. */
    List<RoomTile> pathTowards(Room room, UserItem item, Set<RoomTile> goals, Set<RoomTile> blocked, WiredContext ctx) {
        RoomLayout layout = room.getLayout();
        RoomTile start = layout.getTile(item.getX(), item.getY());
        if (start == null || goals.contains(start)) return List.of();
        Map<RoomTile, RoomTile> previous = new HashMap<>();
        Deque<RoomTile> queue = new ArrayDeque<>();
        previous.put(start, start);
        queue.add(start);
        int searched = 0;
        while (!queue.isEmpty() && searched++ < SEARCH_LIMIT) {
            RoomTile tile = queue.poll();
            for (RoomTile next : layout.getTilesAround(tile)) {
                if (next == null || previous.containsKey(next) || blocked.contains(next)) continue;
                if (next.state == RoomTileState.INVALID || next.state == RoomTileState.BLOCKED) continue;
                if (WiredMoveCarryHelper.getMovementError(room, this, item, next, item.getRotation(), ctx)
                        != FurnitureMovementError.NONE) continue;
                previous.put(next, tile);
                if (goals.contains(next)) return walkBack(previous, start, next);
                queue.add(next);
            }
        }
        return List.of();
    }

    private static List<RoomTile> walkBack(Map<RoomTile, RoomTile> previous, RoomTile start, RoomTile end) {
        List<RoomTile> path = new ArrayList<>();
        for (RoomTile tile = end; tile != start; tile = previous.get(tile)) path.addFirst(tile);
        return path;
    }

    private static Set<RoomTile> footprint(Room room, UserItem item) {
        RoomTile base = room.getLayout().getTile(item.getX(), item.getY());
        if (base == null) return Set.of();
        if (item.getBaseItem() == null) return Set.of(base);
        Set<RoomTile> tiles = room.getLayout()
                .getTilesAt(
                        base, item.getBaseItem().getWidth(), item.getBaseItem().getLength(), item.getRotation());
        return tiles == null || tiles.isEmpty() ? Set.of(base) : tiles;
    }

    @Override
    public boolean requiresTriggeringUser() {
        WiredOfficialBoxState state = this.state();
        return state.intParam(0) == TARGET_USERS && state.userSource(0) == WiredSourceUtil.SOURCE_TRIGGER;
    }
}
