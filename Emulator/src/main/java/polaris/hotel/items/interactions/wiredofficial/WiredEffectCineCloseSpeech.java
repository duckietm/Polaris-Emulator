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
import polaris.hotel.wiredofficial.WiredCinematicTarget;

/**
 * wf_act_cine_close_speech (AIR action 86): closes the speakers' cinematic speech bubbles for the viewers, whose camera
 * must be controlled; the bubbles end as closed by wired. Int param: the speakers are users (user selection 1), else
 * furni (furni selection 0). Legacy code 181.
 */
public class WiredEffectCineCloseSpeech extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 181;

    static final int SPEAKERS_ARE_USERS = 0;
    static final int SPEAKER_USERS = 1;

    public WiredEffectCineCloseSpeech(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineCloseSpeech(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {0};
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
        return new int[] {bool(ints[SPEAKERS_ARE_USERS])};
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        List<WiredCinematicTarget> speakers =
                this.targets(ctx, this.state().intParam(SPEAKERS_ARE_USERS) == 1, 0, SPEAKER_USERS);
        if (speakers.isEmpty()) return;
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.closeSpeech(room, viewer, speakers);
    }

    @Override
    public boolean requiresTriggeringUser() {
        return super.requiresTriggeringUser()
                || (this.state().intParam(SPEAKERS_ARE_USERS) == 1
                        && this.state().userSource(SPEAKER_USERS) == WiredSourceUtil.SOURCE_TRIGGER);
    }
}
