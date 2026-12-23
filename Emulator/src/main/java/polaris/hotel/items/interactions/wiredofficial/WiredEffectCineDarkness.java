package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicOperation;
import polaris.hotel.wiredofficial.WiredCinematicTarget;
import polaris.hotel.wiredofficial.WiredRandomPicks;

/**
 * wf_act_cine_darkness (AIR action 79): darkness with a spotlight for the viewers; needs no control. Of several spot
 * targets one is drawn at random, the same for every viewer. Int params:
 * action (0 on, 1 off), amount (option 0 the value / 1 a variable, the value 0-100, the variable's target), radius
 * in tiles (option, value 1-25, target), shape (0 circle, 1 isometric, 2 lights the target, 3 lights all inside), edge
 * (0 hard, 1 soft, 2 very soft), transition (0 fast, 1 slow) and whether the spot's target is a user. Variables: the
 * amount's and the radius's. Furni selections: the amount's reference, the radius's reference, the spot target; user
 * selections: the viewers, the amount's reference, the radius's reference, the spot target. The server reads the
 * variables and sends op 79's eight params. Legacy code 179.
 */
public class WiredEffectCineDarkness extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 179;
    public static final String MISSING_VARIABLE = "wiredfurni.error.reference_not_found";

    static final int ACTION = 0;
    static final int AMOUNT_OPTION = 1;
    static final int AMOUNT = 2;
    static final int AMOUNT_TARGET = 3;
    static final int RADIUS_OPTION = 4;
    static final int RADIUS = 5;
    static final int RADIUS_TARGET = 6;
    static final int SHAPE = 7;
    static final int EDGE = 8;
    static final int TRANSITION = 9;
    static final int SPOT_IS_USER = 10;

    static final int AMOUNT_FURNI = 0;
    static final int RADIUS_FURNI = 1;
    static final int SPOT_FURNI = 2;
    static final int AMOUNT_USERS = 1;
    static final int RADIUS_USERS = 2;
    static final int SPOT_USERS = 3;

    public WiredEffectCineDarkness(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineDarkness(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {0, 0, 80, 0, 0, 3, 0, 0, 1, 0, 0};
    }

    @Override
    int[] defaultFurniSources() {
        return new int[] {
            WiredSourceUtil.SOURCE_SELECTED, WiredOfficialBoxState.SOURCE_SECOND_PICKS, WiredSourceUtil.SOURCE_SELECTED
        };
    }

    @Override
    int[] defaultUserSources() {
        return new int[] {
            WiredSourceUtil.SOURCE_TRIGGER,
            WiredSourceUtil.SOURCE_TRIGGER,
            WiredSourceUtil.SOURCE_TRIGGER,
            WiredSourceUtil.SOURCE_TRIGGER
        };
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        int[] kept = {
            bool(ints[ACTION]),
            bool(ints[AMOUNT_OPTION]),
            clamp(ints[AMOUNT], 0, 100),
            WiredValueVariable.normalizeTarget(ints[AMOUNT_TARGET]),
            bool(ints[RADIUS_OPTION]),
            clamp(ints[RADIUS], 1, 25),
            WiredValueVariable.normalizeTarget(ints[RADIUS_TARGET]),
            clamp(ints[SHAPE], 0, 3),
            clamp(ints[EDGE], 0, 2),
            bool(ints[TRANSITION]),
            bool(ints[SPOT_IS_USER])
        };
        if (kept[ACTION] == 0) {
            String[] variables = settings.getVariableIds();
            if (kept[AMOUNT_OPTION] == 1 && !chosen(variables, 0))
                throw new WiredSaveRefusedException(MISSING_VARIABLE);
            if (kept[RADIUS_OPTION] == 1 && !chosen(variables, 1))
                throw new WiredSaveRefusedException(MISSING_VARIABLE);
        }
        return kept;
    }

    static boolean chosen(String[] variables, int slot) {
        return variables != null
                && slot < variables.length
                && variables[slot] != null
                && !variables[slot].isBlank()
                && !WiredVariableIds.NONE.equals(variables[slot].trim());
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredCinematicOperation operation = this.operation(ctx, room);
        if (operation == null) return;
        for (User viewer : this.viewers(ctx, room)) WiredCinematic.darkness(room, viewer, operation);
    }

    /** Op 79 for this run; null when a variable the box reads has no value. */
    WiredCinematicOperation operation(WiredContext ctx, Room room) {
        WiredOfficialBoxState state = this.state();
        int shape = state.intParam(SHAPE);
        int edge = state.intParam(EDGE);
        int transition = state.intParam(TRANSITION);
        if (state.intParam(ACTION) != 0) {
            return WiredCinematicOperation.darkness(
                    1, state.intParam(AMOUNT), state.intParam(RADIUS), shape, edge, transition, null);
        }
        Integer amount = this.value(ctx, room, AMOUNT_OPTION, AMOUNT, AMOUNT_TARGET, state.variableId(), 0);
        Integer radius = this.value(ctx, room, RADIUS_OPTION, RADIUS, RADIUS_TARGET, state.variableId2(), 1);
        if (amount == null || radius == null) return null;
        List<WiredCinematicTarget> spots = this.targets(ctx, state.intParam(SPOT_IS_USER) == 1, SPOT_FURNI, SPOT_USERS);
        return WiredCinematicOperation.darkness(
                0, clamp(amount, 0, 100), clamp(radius, 1, 25), shape, edge, transition, WiredRandomPicks.one(spots));
    }

    /** The amount (reference 0) or the radius (1): the box's value, or its variable's on the reference's holders. */
    private Integer value(
            WiredContext ctx, Room room, int option, int literal, int target, String variable, int reference) {
        WiredOfficialBoxState state = this.state();
        if (state.intParam(option) != 1) return state.intParam(literal);
        int furniSlot = reference == 0 ? AMOUNT_FURNI : RADIUS_FURNI;
        return WiredRandomPicks.value(
                ctx,
                room,
                state.intParam(target),
                WiredVariableIds.boxIdOf(variable),
                this.variableFurniSource(furniSlot),
                this.sourcePicks(room, furniSlot),
                state.userSource(reference == 0 ? AMOUNT_USERS : RADIUS_USERS));
    }
}
