package polaris.hotel.wiredofficial;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionEffectGiver;
import polaris.hotel.items.interactions.InteractionEffectTile;
import polaris.hotel.items.interactions.InteractionEffectToggle;
import polaris.hotel.items.interactions.InteractionEffectVendingMachine;
import polaris.hotel.items.interactions.InteractionEffectVendingMachineNoSides;
import polaris.hotel.items.interactions.InteractionTileEffectProvider;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserGender;
import polaris.hotel.users.UserItem;

/**
 * The effects of the official user effect boxes (wf_act_give_user_effect, its sandbox twin and wf_cnd_(not_)user_has_effect).
 *
 * <p>The editor's list (wired context entry 13) is {@code 0} (none), then the ids of {@code wired.user_effect.allowed},
 * then the effects of the FX furni placed in the room. FX furni are the furni whose interaction gives an effect: effect
 * tiles and toggles (their male and female effect), effect givers and effect vending machines (their vending items) and
 * effect provider tiles (their configured effect). The sandbox box takes any id from 0 except those of
 * {@code wired.user_effect.sandbox_blocked}.
 *
 * <p>A WIRED effect is put on as wf_act_give_effect puts its effect on (an effect for a higher rank is never put on a
 * user below it, a rider keeps the saddle's effect, effects off in the room give nothing) and marked as the effect of a
 * box, so "none" (0) takes it off again and leaves an effect from anywhere else alone.
 */
public final class WiredUserEffects {
    /** Comma list of the effect ids the non-sandbox boxes may use besides the room's FX furni effects. */
    public static final String ALLOWED_KEY = "wired.user_effect.allowed";
    /** Comma list of the effect ids the sandbox box refuses. */
    public static final String SANDBOX_BLOCKED_KEY = "wired.user_effect.sandbox_blocked";

    public static final String INVALID_EFFECT = "wiredfurni.error.user_effect.invalid_effect";
    public static final String REQUIRE_FX_FURNI = "wiredfurni.error.user_effect.require_fx_furni";
    public static final String INVALID_SANDBOX_EFFECT = "wiredfurni.error.user_effect.invalid_sandbox_effect";

    /** The editor's pseudo option for "the effect of the picked FX furni"; never stored as an effect id. */
    public static final int FROM_FX_FURNI_OPTION = -1;

    /** The give effect priority a WIRED effect carries: the highest, as a box set to always replace. */
    static final int WIRED_PRIORITY = 2;

    private WiredUserEffects() {}

    /** The effects an FX furni gives, each once, in its own order; empty for any other furni. */
    public static List<Integer> fxEffects(UserItem item) {
        Set<Integer> effects = new LinkedHashSet<>();
        if (item == null) return List.of();
        Item base = item.getBaseItem();
        if (item instanceof InteractionEffectTile || item instanceof InteractionEffectToggle) {
            if (base != null) {
                effects.add(base.getEffectM());
                effects.add(base.getEffectF());
            }
        } else if (item instanceof InteractionEffectGiver
                || item instanceof InteractionEffectVendingMachine
                || item instanceof InteractionEffectVendingMachineNoSides) {
            IntArrayList vending = base != null ? base.getVendingItems() : null;
            if (vending != null) for (int effect : vending) effects.add(effect);
        } else if (item instanceof InteractionTileEffectProvider provider) {
            effects.add(parse(provider.values.get("effectId")));
        }
        effects.removeIf(effect -> effect == null || effect <= 0);
        return List.copyOf(effects);
    }

    /** Whether the furni gives an effect. */
    public static boolean isFxFurni(UserItem item) {
        return !fxEffects(item).isEmpty();
    }

    /**
     * The effect an FX furni would give this user: a tile's or toggle's effect for the user's gender, the first effect
     * of the others; 0 when it gives none.
     */
    public static int fxEffectFor(UserItem item, User user) {
        List<Integer> effects = fxEffects(item);
        if (effects.isEmpty()) return 0;
        if ((item instanceof InteractionEffectTile || item instanceof InteractionEffectToggle)
                && item.getBaseItem() != null) {
            boolean female = user != null
                    && user.getUserInfo() != null
                    && user.getUserInfo().getGender() == UserGender.F;
            int effect = female
                    ? item.getBaseItem().getEffectF()
                    : item.getBaseItem().getEffectM();
            if (effect > 0) return effect;
        }
        return effects.getFirst();
    }

    /** The effects of the FX furni placed in the room, each once. */
    public static Set<Integer> roomFxEffects(Room room) {
        Set<Integer> effects = new LinkedHashSet<>();
        if (room == null) return effects;
        Collection<UserItem> items = room.getFloorItems();
        if (items == null) return effects;
        for (UserItem item : items) effects.addAll(fxEffects(item));
        return effects;
    }

    /** The editor's effect list (wired context entry 13): 0, the configured ids, the room's FX furni effects. */
    public static List<Integer> allowedEffects(Room room) {
        Set<Integer> effects = new LinkedHashSet<>();
        effects.add(0);
        effects.addAll(configured(ALLOWED_KEY));
        effects.addAll(roomFxEffects(room));
        return new ArrayList<>(effects);
    }

    /** Whether a non-sandbox box may use the effect in this room. */
    public static boolean isAllowed(Room room, int effectId) {
        return effectId >= 0 && allowedEffects(room).contains(effectId);
    }

    /** Whether the sandbox box may use the effect: not negative and not blocked by the hotel. */
    public static boolean isSandboxAllowed(int effectId) {
        return effectId >= 0 && !configured(SANDBOX_BLOCKED_KEY).contains(effectId);
    }

    /** Whether the effect is reserved for a rank above this user's, as :enable and the give effect box check. */
    public static boolean blockedForRank(int effectId, User user) {
        if (effectId <= 0
                || user == null
                || user.getUserInfo() == null
                || user.getUserInfo().getRank() == null) {
            return false;
        }
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return environment != null
                && environment.getPermissionsManager() != null
                && environment
                        .getPermissionsManager()
                        .isEffectBlocked(effectId, user.getUserInfo().getRank().getId());
    }

    /**
     * Puts the WIRED effect on the unit; 0 takes off the effect a box gave (any other effect is left alone). Returns
     * whether the unit now wears what was asked.
     */
    public static boolean give(Room room, RoomUnit unit, int effectId) {
        if (room == null || unit == null || effectId < 0) return false;
        if (effectId == 0) {
            if (unit.getWiredEffectPriority() < 0) return false;
            room.giveEffect(unit, 0, Integer.MAX_VALUE);
            unit.setWiredEffect(0, -1);
            return true;
        }
        if (blockedForRank(effectId, room.getUser(unit))) return false;
        room.giveEffect(unit, effectId, Integer.MAX_VALUE);
        // Effects off in the room, or a rider: the effect did not change, so it is not a WIRED effect.
        if (unit.getEffectId() != effectId) return false;
        unit.setWiredEffect(effectId, WIRED_PRIORITY);
        return true;
    }

    /** The WIRED effect the unit wears now; 0 for none, or for an effect that did not come from a box. */
    public static int worn(RoomUnit unit) {
        return unit != null && unit.getWiredEffectPriority() >= 0 ? unit.getEffectId() : 0;
    }

    /** The ids of a comma list setting, each once; anything that is not a number is skipped. */
    static Set<Integer> configured(String key) {
        ConfigurationManager configuration = WiredPlatform.configuration();
        String value = configuration != null ? configuration.getValue(key, "") : "";
        return parseList(value);
    }

    static Set<Integer> parseList(String value) {
        Set<Integer> ids = new LinkedHashSet<>();
        if (value == null || value.isBlank()) return ids;
        for (String part : value.split("[,;\\s]+")) {
            int id = parse(part);
            if (id >= 0 && !part.isBlank()) ids.add(id);
        }
        return ids;
    }

    private static int parse(String text) {
        if (text == null) return -1;
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException _) {
            return -1;
        }
    }
}
