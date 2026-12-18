package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wiredofficial.WiredCinematic;

/**
 * wf_act_cine_stop_camera (AIR action 70): gives the viewers their camera back. Int params: zoom-back time ms
 * (0-20000) and whether the effects that need no control stop too. Closes every speech bubble (closed by wired). Works
 * without control too. Legacy code 173.
 */
public class WiredEffectCineStopCamera extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 173;

    public WiredEffectCineStopCamera(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineStopCamera(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {800, 0};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        return new int[] {clamp(ints[0], 0, 20_000), bool(ints[1])};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        int duration = this.state().intParam(0);
        boolean stopEffects = this.state().intParam(1) == 1;
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.stop(room, viewer, duration, stopEffects);
    }
}
