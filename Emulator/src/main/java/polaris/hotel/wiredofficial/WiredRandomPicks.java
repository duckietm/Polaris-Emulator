package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredPointerVariableSupport;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;

/** What the cinematic boxes draw at random: who gets which of several targets, and whose variable is read. */
public final class WiredRandomPicks {
    private WiredRandomPicks() {}

    /** One target for each of {@code takers}, at random and all different while there are enough; empty for none. */
    public static <T> List<T> deal(List<T> targets, int takers) {
        List<T> dealt = new ArrayList<>();
        if (targets == null || targets.isEmpty()) return dealt;
        List<T> shuffled = new ArrayList<>(targets);
        Collections.shuffle(shuffled);
        for (int i = 0; i < takers; i++) dealt.add(shuffled.get(i % shuffled.size()));
        return dealt;
    }

    /** A random target, or null for none. */
    public static <T> T one(List<T> targets) {
        return targets == null || targets.isEmpty() ? null : deal(targets, 1).getFirst();
    }

    /**
     * {@link WiredValueVariable#read} on a random holder that has the variable instead of the first; null when none
     * has.
     */
    public static Integer value(
            WiredContext ctx,
            Room room,
            int target,
            int variableId,
            int furniSource,
            Collection<UserItem> picked,
            int userSource) {
        if (target == WiredValueVariable.TARGET_GLOBAL || target == WiredValueVariable.TARGET_CONTEXT) {
            return WiredValueVariable.read(ctx, room, target, variableId, furniSource, picked, userSource);
        }
        if (room == null || variableId <= 0) return null;
        int resolved = WiredPointerVariableSupport.resolve(ctx, room, variableId);
        if (resolved <= 0) return null;
        List<Integer> values = new ArrayList<>();
        if (target == WiredValueVariable.TARGET_USER) {
            var variables = room.getUserVariableManager();
            if (variables.getDefinitionInfo(resolved) == null) return null;
            for (RoomUnit unit : WiredSourceUtil.resolveUsers(ctx, userSource)) {
                int holder = unit == null ? 0 : UserVariableHolders.of(room, unit);
                if (holder != 0 && variables.hasVariable(holder, resolved)) {
                    values.add(variables.getCurrentValue(holder, resolved));
                }
            }
        } else {
            var variables = room.getFurniVariableManager();
            if (variables.getDefinitionInfo(resolved) == null) return null;
            for (UserItem item : WiredSourceUtil.resolveItems(ctx, furniSource, picked)) {
                if (item != null && variables.hasVariable(item.getId(), resolved)) {
                    values.add(variables.getCurrentValue(item.getId(), resolved));
                }
            }
        }
        return one(values);
    }
}
