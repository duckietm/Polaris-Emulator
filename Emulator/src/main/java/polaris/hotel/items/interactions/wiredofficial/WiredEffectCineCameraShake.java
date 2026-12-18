package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicOperation;

/**
 * wf_act_cine_camera_shake (AIR action 71): shakes the viewers' controlled camera. Int params: time ms (0-60000) and
 * strength in pixels (1-20). Legacy code 174.
 */
public class WiredEffectCineCameraShake extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 174;

    public WiredEffectCineCameraShake(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineCameraShake(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {1000, 8};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        return new int[] {clamp(ints[0], 0, 60_000), clamp(ints[1], 1, 20)};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredCinematicOperation shake = WiredCinematicOperation.shake(
                this.state().intParam(0), this.state().intParam(1));
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.sendControlled(room, viewer, shake);
    }
}
