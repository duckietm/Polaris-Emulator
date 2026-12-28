package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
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
import polaris.hotel.wiredofficial.WiredRandomPicks;

/**
 * wf_act_move_furni_towards (AIR action 81): each run moves each furni of the first selection up to int param 1 tiles
 * (1-100) along a path towards one target, picked at random for the whole run: one of the users of the user selection
 * (int param 0 = 1) or of the furni of the second selection (0). The furni goes onto a target furni it can stand on and
 * stops next to a user or any other furni ({@link FurniTowardsRoute}). The path follows the normal furni moving rules,
 * diagonals included; furni with no path stay, and so do those beyond the room's {@link FurniTowardsBudget} until the
 * next run. Legacy code 165.
 */
public class WiredEffectMoveFurniTowardsTarget extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 165;
    static final String INVALID_DISTANCE = "wiredfurni.error.move_towards.distance";
    static final int TARGET_FURNI = 0;
    static final int TARGET_USERS = 1;
    static final int MAX_TILES = 100;

    /** Where the next run starts in its furni: the first one the room's search budget left out. */
    private volatile int nextFirst;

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

        FurniTowardsRoute.Target target = target(room, users ? targetUnits : targetFurni);
        if (target == null) return;
        FurniTowardsBudget budget = FurniTowardsBudget.of(room);
        int first = this.nextFirst;
        this.nextFirst = 0;
        for (int index = 0; index < moving.size(); index++) {
            if (budget.isSpent(System.nanoTime())) {
                this.nextFirst = (first + index) % moving.size();
                return;
            }
            UserItem item = moving.get((first + index) % moving.size());
            FurniTowardsRoute route = this.route(room, item, target, ctx);
            List<int[]> path = route.walk(item.getX(), item.getY(), steps);
            budget.spend(route.work());
            if (path.isEmpty()) continue;
            int[] end = path.getLast();
            RoomTile destination = room.getLayout().getTile((short) end[0], (short) end[1]);
            WiredMoveCarryHelper.moveFurni(room, this, item, destination, item.getRotation(), null, false, ctx);
        }
    }

    /** One of the targets, at random: every furni of the run goes there. */
    private static FurniTowardsRoute.Target target(Room room, List<?> targets) {
        Object picked = WiredRandomPicks.one(targets);
        if (picked instanceof RoomUnit unit) {
            RoomTile tile = unit.getCurrentLocation();
            return tile == null ? null : new FurniTowardsRoute.Target(tile.x, tile.y, 1, 1, true);
        }
        if (picked instanceof UserItem item) {
            int[] size = size(room, item);
            return new FurniTowardsRoute.Target(item.getX(), item.getY(), size[0], size[1], false);
        }
        return null;
    }

    private FurniTowardsRoute route(Room room, UserItem item, FurniTowardsRoute.Target target, WiredContext ctx) {
        RoomLayout layout = room.getLayout();
        int[] size = size(room, item);
        boolean level =
                WiredMoveCarryHelper.getUserMovementPhysics(room, this, ctx).isKeepAltitude();
        return new FurniTowardsRoute(
                layout.getMapSizeX(), layout.getMapSizeY(), size[0], size[1], target, new FurniTowardsRoute.Ground() {
                    @Override
                    public boolean fits(int x, int y) {
                        RoomTile tile = layout.getTile((short) x, (short) y);
                        return tile != null
                                && tile.state != RoomTileState.INVALID
                                && WiredMoveCarryHelper.getMovementError(
                                                room,
                                                WiredEffectMoveFurniTowardsTarget.this,
                                                item,
                                                tile,
                                                item.getRotation(),
                                                ctx)
                                        == FurnitureMovementError.NONE;
                    }

                    @Override
                    public double height(int x, int y) {
                        double height = 0;
                        if (level) return height;
                        for (int cellX = x; cellX < x + size[0]; cellX++) {
                            for (int cellY = y; cellY < y + size[1]; cellY++) {
                                if (layout.getTile((short) cellX, (short) cellY) == null) continue;
                                height = Math.max(
                                        height, room.getStackHeight((short) cellX, (short) cellY, false, item));
                            }
                        }
                        return height;
                    }
                });
    }

    /** The tiles the furni covers along x and y from its origin, as it is turned now. */
    private static int[] size(Room room, UserItem item) {
        int width = 1;
        int length = 1;
        for (RoomTile tile : footprint(room, item)) {
            width = Math.max(width, tile.x - item.getX() + 1);
            length = Math.max(length, tile.y - item.getY() + 1);
        }
        return new int[] {width, length};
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
