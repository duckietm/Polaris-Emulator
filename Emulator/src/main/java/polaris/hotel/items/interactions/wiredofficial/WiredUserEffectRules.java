package polaris.hotel.items.interactions.wiredofficial;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.hotel.wiredofficial.WiredUserEffects;

/** The save rules and the FX furni lookup the user effect action and conditions share (int params effect, fromFx). */
final class WiredUserEffectRules {
    private WiredUserEffectRules() {}

    /** Refuses an effect outside the room's list, or the "from FX furni" mode without FX furni picked. */
    static void validate(WiredSettings settings, Room room) {
        int effectId = WiredOfficialBoxState.sentInt(settings, 0);
        boolean fromFx = WiredOfficialBoxState.sentInt(settings, 1) == 1;
        if (fromFx) {
            if (!WiredOfficialBoxState.sentPicksSource(settings, 0)) return;
            List<UserItem> picked = WiredOfficialBoxState.sentItems(room, settings.getFurniIds());
            if (picked.isEmpty() || !picked.stream().allMatch(WiredUserEffects::isFxFurni)) {
                throw new WiredSaveRefusedException(WiredUserEffects.REQUIRE_FX_FURNI);
            }
            return;
        }
        if (!WiredUserEffects.isAllowed(room, effectId)) {
            throw new WiredSaveRefusedException(WiredUserEffects.INVALID_EFFECT);
        }
    }

    /** The FX furni of a box's furni selection this run. */
    static List<UserItem> fxFurni(List<UserItem> items) {
        return items.stream().filter(WiredUserEffects::isFxFurni).toList();
    }

    /** Every effect the FX furni give. */
    static Set<Integer> fxEffects(List<UserItem> items) {
        Set<Integer> effects = new LinkedHashSet<>();
        for (UserItem item : items) effects.addAll(WiredUserEffects.fxEffects(item));
        return effects;
    }
}
