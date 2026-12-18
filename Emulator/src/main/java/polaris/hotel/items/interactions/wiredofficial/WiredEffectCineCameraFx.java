package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Set;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wiredofficial.WiredCinematic;

/**
 * wf_act_cine_camera_fx (AIR action 75): a camera effect for the viewers. Int params: type (0 damage, 1 poison, 2
 * dizziness, 3 flash, 4 heal, 5 shock, 6 low health, 8 clear all, 9 blur; anything else reads as damage), time ms
 * (1000-60000; 0 "stay active" only for 1, 2, 6 and 9), strength percent (0-100, 0 fades the type out) and the shock's
 * shake. Dizziness, flash and blur work only while the camera is controlled. Legacy code 178.
 */
public class WiredEffectCineCameraFx extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 178;

    static final Set<Integer> TYPES = Set.of(0, 1, 2, 3, 4, 5, 6, 8, 9);
    static final Set<Integer> MAY_STAY_ACTIVE = Set.of(1, 2, 6, 9);

    public WiredEffectCineCameraFx(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineCameraFx(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {0, 1000, 50, 0};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        int type = TYPES.contains(ints[0]) ? ints[0] : 0;
        int duration = ints[1] == 0 && MAY_STAY_ACTIVE.contains(type) ? 0 : clamp(ints[1], 1000, 60_000);
        return new int[] {type, duration, clamp(ints[2], 0, 100), bool(ints[3])};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        int type = this.state().intParam(0);
        int duration = this.state().intParam(1);
        int strength = this.state().intParam(2);
        boolean shake = this.state().intParam(3) == 1;
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.fx(room, viewer, type, duration, strength, shake);
    }
}
