package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredUserEffects;

/**
 * wf_act_give_user_effect_sandbox (AIR action 84): gives the users any WIRED effect id (int param 0) the hotel does not
 * block; 0 takes the WIRED effect off. Legacy code 168.
 */
public class WiredEffectGiveUserEffectSandbox extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 168;

    public WiredEffectGiveUserEffectSandbox(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectGiveUserEffectSandbox(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(new int[] {0}, new int[0], new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        if (!WiredUserEffects.isSandboxAllowed(WiredOfficialBoxState.sentInt(settings, 0))) {
            throw new WiredSaveRefusedException(WiredUserEffects.INVALID_SANDBOX_EFFECT);
        }
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.EFFECT_ID;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        int effectId = this.state().intParam(0);
        // A block added after the save holds at once.
        if (room == null || !WiredUserEffects.isSandboxAllowed(effectId)) return;
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            if (unit.getRoomUnitType() == RoomUnitType.USER) WiredUserEffects.give(room, unit, effectId);
        }
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.state().userSource(0) == WiredSourceUtil.SOURCE_TRIGGER;
    }
}
