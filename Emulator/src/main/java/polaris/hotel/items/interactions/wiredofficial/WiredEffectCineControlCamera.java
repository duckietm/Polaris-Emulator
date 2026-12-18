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
 * wf_act_cine_control_camera (AIR action 76): WIRED takes the viewers' camera. Int params, sent as op 76's: allow
 * walking, keep the chat bar (only with 7), allow zooming, start zoom in hundredths (50-1600), zoom time ms (0-20000),
 * allow furni interaction, allow skipping, keep the room's speech bubbles, allow clicking users, allow clicking furni.
 * Legacy code 172.
 */
public class WiredEffectCineControlCamera extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 172;

    static final int CHAT = 1;
    static final int START_ZOOM = 3;
    static final int ZOOM_MS = 4;
    static final int ROOM_BUBBLES = 7;

    public WiredEffectCineControlCamera(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineControlCamera(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {0, 0, 0, 200, 800, 0, 0, 0, 0, 0};
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        int[] kept = new int[ints.length];
        for (int i = 0; i < ints.length; i++) kept[i] = bool(ints[i]);
        kept[START_ZOOM] = clamp(ints[START_ZOOM], 50, 1600);
        kept[ZOOM_MS] = clamp(ints[ZOOM_MS], 0, 20_000);
        // The chat bar option is a child of "keep the speech bubbles" and is off without it.
        if (kept[ROOM_BUBBLES] == 0) kept[CHAT] = 0;
        return kept;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        int[] params = new int[this.defaultInts().length];
        for (int i = 0; i < params.length; i++) params[i] = this.state().intParam(i);
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.control(room, viewer, params);
    }
}
