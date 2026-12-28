package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredRandomPicks;
import polaris.hotel.wiredofficial.WiredUserEffects;

/**
 * wf_act_give_user_effect (AIR action 83): gives the users a WIRED effect, from the room's list (int param 0, 0 takes
 * the WIRED effect off) or the effect of one of the picked FX furni (int param 1 set), picked at random for
 * all users of the run. Legacy code 167.
 */
public class WiredEffectGiveUserEffect extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 167;

    public WiredEffectGiveUserEffect(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectGiveUserEffect(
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
                new int[] {0, 0}, new int[] {WiredSourceUtil.SOURCE_SELECTED}, new int[] {WiredSourceUtil.SOURCE_TRIGGER
                });
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        WiredUserEffectRules.validate(settings, room);
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.EFFECT_ID;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredOfficialBoxState state = this.state();
        boolean fromFx = state.intParam(1) == 1;
        List<UserItem> fxFurni = fromFx ? WiredUserEffectRules.fxFurni(state.items(ctx, 0)) : List.of();
        if (fromFx && fxFurni.isEmpty()) return;
        UserItem fx = fromFx ? WiredRandomPicks.one(fxFurni) : null;
        for (RoomUnit unit : state.users(ctx, 0)) {
            if (unit.getRoomUnitType() != RoomUnitType.USER) continue;
            int effectId = fromFx ? WiredUserEffects.fxEffectFor(fx, room.getUser(unit)) : state.intParam(0);
            if (fromFx && effectId <= 0) continue;
            WiredUserEffects.give(room, unit, effectId);
        }
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.state().userSource(0) == WiredSourceUtil.SOURCE_TRIGGER;
    }
}
