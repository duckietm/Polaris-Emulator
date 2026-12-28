package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.WiredConditionType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredQuantifier;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredOfficialQuantifier;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.hotel.wiredofficial.WiredUserEffects;
import polaris.messages.ServerMessage;

/**
 * wf_cnd_user_has_effect (AIR condition 49): the users wear the WIRED effect of int param 0 (0: no WIRED effect), or with
 * int param 1 set any effect of the picked FX furni. An effect a user put on themselves does not count. All or any of the users, by the quantifier.
 */
public class WiredConditionUserHasUserEffect extends InteractionWiredCondition
        implements WiredOfficialQuantifier, WiredOfficialSources {
    public static final int CODE = 49;

    private volatile WiredOfficialBoxState state;

    public WiredConditionUserHasUserEffect(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionUserHasUserEffect(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The code the editor knows the box by. */
    int code() {
        return CODE;
    }

    /** Whether the box answers the other way round (the "not" twin). */
    boolean negated() {
        return false;
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = new WiredOfficialBoxState(
                            new int[] {0, 0},
                            new int[] {WiredSourceUtil.SOURCE_SELECTED},
                            new int[] {WiredSourceUtil.SOURCE_TRIGGER});
                    this.state = current;
                }
            }
        }
        return current;
    }

    @Override
    public WiredConditionType getType() {
        return this.negated() ? WiredConditionType.NOT_USER_ATTRIBUTE : WiredConditionType.USER_ATTRIBUTE;
    }

    @Override
    public boolean evaluate(WiredContext ctx) {
        WiredOfficialBoxState state = this.state();
        boolean requireAll = state.quantifier() != 1;
        List<RoomUnit> targets = state.users(ctx, 0);
        if (ctx.room() == null || targets.isEmpty()) {
            return this.negated()
                    ? WiredQuantifier.overEmptyNegated(requireAll)
                    : WiredQuantifier.overEmpty(requireAll);
        }
        boolean fromFx = state.intParam(1) == 1;
        Set<Integer> fxEffects = fromFx ? WiredUserEffectRules.fxEffects(state.items(ctx, 0)) : Set.of();
        int effectId = state.intParam(0);
        List<Boolean> results = new ArrayList<>();
        for (RoomUnit unit : targets) {
            int worn = WiredUserEffects.worn(unit);
            results.add(fromFx ? worn > 0 && fxEffects.contains(worn) : worn == effectId);
        }
        return this.negated() != WiredQuantifier.fold(results, requireAll);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        this.state().writeLegacyHead(message, this, room, WiredManager.MAXIMUM_FURNI_SELECTION, this.code());
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        Room room = settings.getRoom();
        WiredUserEffectRules.validate(settings, room);
        this.state().save(settings, room);
        return true;
    }

    @Override
    public String getWiredData() {
        return this.state().toJson(0);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.state().load(set.getString("wired_data"));
    }

    @Override
    public void onPickUp() {
        this.state().reset();
    }

    @Override
    public int officialQuantifierCode() {
        return this.state().quantifier();
    }

    @Override
    public int[] officialFurniSources() {
        return this.state().furniSources();
    }

    @Override
    public int[] officialUserSources() {
        return this.state().userSources();
    }
}
