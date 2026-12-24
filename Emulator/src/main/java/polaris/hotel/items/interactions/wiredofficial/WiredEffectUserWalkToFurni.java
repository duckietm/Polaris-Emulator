package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomTile;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredRandomPicks;
import polaris.hotel.wiredofficial.WiredRuntimeErrors;
import polaris.hotel.wiredofficial.WiredWalkTargets;

/**
 * wf_act_user_walk_to_furni (AIR action 78): each user walks to the nearest free tile of a random
 * target furni. As in Habbo this only works while WIRED controls the user's camera (wf_act_cine_control_camera sets
 * {@link #CAMERA_CONTROLLED_KEY}, {@link WiredCinematic}); the walk goes even when the control refuses the user's own
 * walking. Legacy code 164.
 */
public class WiredEffectUserWalkToFurni extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 164;
    /** Room unit cacheable flag the cinematic camera control sets while WIRED controls the user's camera. */
    static final String CAMERA_CONTROLLED_KEY = WiredCinematic.CAMERA_CONTROLLED_KEY;

    public WiredEffectUserWalkToFurni(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectUserWalkToFurni(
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
                new int[0], new int[] {WiredSourceUtil.SOURCE_SELECTED}, new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        // No parameters to check.
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.WALK_TO_FURNI;
    }

    /** Whether WIRED controls the unit's camera. */
    static boolean cameraControlled(RoomUnit unit) {
        return unit != null && Boolean.TRUE.equals(unit.getCacheable().get(CAMERA_CONTROLLED_KEY));
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null || room.getLayout() == null) return;
        List<UserItem> targets = this.state().floorItems(ctx, 0);
        if (targets.isEmpty()) return;
        List<RoomUnit> walkers = new ArrayList<>();
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            if (unit.getRoomUnitType() != RoomUnitType.USER) continue;
            if (cameraControlled(unit)) walkers.add(unit);
            else WiredRuntimeErrors.send(room, WiredCinematic.NOT_CONTROLLED_ERROR);
        }
        List<UserItem> dealt = WiredRandomPicks.deal(targets, walkers.size());
        for (int i = 0; i < walkers.size(); i++) {
            RoomUnit unit = walkers.get(i);
            RoomTile tile = WiredWalkTargets.reachableTile(room, unit, List.of(dealt.get(i)));
            if (tile != null && !tile.equals(unit.getCurrentLocation())) unit.setGoalLocation(tile);
        }
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.state().userSource(0) == WiredSourceUtil.SOURCE_TRIGGER;
    }

    @Override
    protected long requiredCooldown() {
        return COOLDOWN_MOVEMENT;
    }
}
