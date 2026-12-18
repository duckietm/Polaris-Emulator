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
 * wf_act_cine_zoom_camera (AIR action 74): zooms the viewers' controlled camera. Int params: time ms (0-20000) and
 * zoom in hundredths (50-1600). Legacy code 177.
 */
public class WiredEffectCineZoomCamera extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 177;

    public WiredEffectCineZoomCamera(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineZoomCamera(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {800, 200};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        return new int[] {clamp(ints[0], 0, 20_000), clamp(ints[1], 50, 1600)};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredCinematicOperation zoom = WiredCinematicOperation.zoom(
                this.state().intParam(0), this.state().intParam(1));
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.sendControlled(room, viewer, zoom);
    }
}
