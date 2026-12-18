package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicOperation;
import polaris.hotel.wiredofficial.WiredCinematicTarget;

/**
 * wf_act_cine_move_camera (AIR action 72): moves the viewers' controlled camera to the first camera target, a furni
 * (furni selection 0) or a user (user selection 1, int param 2 set). Int params: time ms (100-20000) and easing (1
 * linear, 2 ease in, 3 ease out, 4 both; 0 reads as linear). Legacy code 175.
 */
public class WiredEffectCineMoveCamera extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 175;

    static final int TARGET_IS_USERS = 2;
    static final int TARGET_USERS = 1;

    public WiredEffectCineMoveCamera(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineMoveCamera(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {800, 1, 0};
    }

    @Override
    int[] defaultFurniSources() {
        return new int[] {WiredSourceUtil.SOURCE_SELECTED};
    }

    @Override
    int[] defaultUserSources() {
        return new int[] {WiredSourceUtil.SOURCE_TRIGGER, WiredSourceUtil.SOURCE_TRIGGER};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        int easing = ints[1] >= 1 && ints[1] <= 4 ? ints[1] : 1;
        return new int[] {clamp(ints[0], 100, 20_000), easing, bool(ints[TARGET_IS_USERS])};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        List<WiredCinematicTarget> targets =
                this.targets(ctx, this.state().intParam(TARGET_IS_USERS) == 1, 0, TARGET_USERS);
        if (targets.isEmpty()) return;
        WiredCinematicOperation move = WiredCinematicOperation.move(
                this.state().intParam(0), this.state().intParam(1), targets.getFirst());
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.sendControlled(room, viewer, move);
    }

    @Override
    public boolean requiresTriggeringUser() {
        return super.requiresTriggeringUser()
                || (this.state().intParam(TARGET_IS_USERS) == 1
                        && this.state().userSource(TARGET_USERS) == WiredSourceUtil.SOURCE_TRIGGER);
    }
}
