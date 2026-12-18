package polaris.hotel.wiredofficial;

import polaris.hotel.items.interactions.wired.WiredComparison;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredInternalVariableSupport;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wired.protocol.WiredVariableTargets;
import polaris.hotel.wiredofficial.WiredContextMenuItemData.Predicate;

/**
 * The predicates of a context menu item, on the room's wired variables: a variable exists, does not exist, or exists
 * and its value compares (official comparisons 0 {@code <}, 1 {@code =}, 2 {@code >}, 3 {@code <=}, 4 {@code !=}, 5
 * {@code >=}) with a constant or another variable.
 *
 * <p>Holders: a global variable is the room's; a user variable is the viewer's (user source 0) or, in a user menu, the
 * clicked unit's (11); a furni variable is the clicked furni's (furni menu only). Variables are read as the variable
 * conditions read them: our boxes' variables through the room's variable managers, the built-in ones through
 * {@link WiredInternalVariableSupport}.
 */
final class WiredContextMenuVariables {
    private WiredContextMenuVariables() {}

    /** Who a predicate's variables belong to in one evaluation. */
    record Holders(Room room, RoomUnit viewer, RoomUnit clickedUnit, UserItem clickedFurni) {}

    /** A variable as read on one holder: whether the holder has it, and its value (null when it has none). */
    record Read(boolean exists, Integer value) {
        static final Read NONE = new Read(false, null);
    }

    /** Whether an active predicate holds; an inactive one always does. */
    static boolean holds(Predicate predicate, Holders holders) {
        if (!predicate.active()) return true;
        Read read = read(holders, predicate.target(), predicate.token(), predicate.userSource());
        return switch (predicate.mode()) {
            case WiredContextMenuItemData.MODE_EXISTS -> read.exists();
            case WiredContextMenuItemData.MODE_ABSENT -> !read.exists();
            case WiredContextMenuItemData.MODE_MATCHES -> {
                if (!read.exists() || read.value() == null) yield false;
                Integer reference = predicate.referenceKind() == WiredContextMenuItemData.REFERENCE_VARIABLE
                        ? referenceValue(predicate, holders)
                        : Integer.valueOf(predicate.constant());
                yield reference != null && compare(read.value(), reference, predicate.comparator());
            }
            default -> false;
        };
    }

    private static Integer referenceValue(Predicate predicate, Holders holders) {
        Read reference =
                read(holders, predicate.referenceTarget(), predicate.referenceToken(), predicate.referenceUserSource());
        return reference.exists() ? reference.value() : null;
    }

    /** Official comparison of two values; anything unknown never holds. */
    static boolean compare(int value, int reference, int comparator) {
        if (comparator < WiredComparison.LESS || comparator > WiredComparison.GREATER_EQUAL) return false;
        return WiredComparison.compare(value, reference, comparator);
    }

    /** The variable {@code token} of official target {@code target} on the holder the source names. */
    static Read read(Holders holders, int target, String token, int userSource) {
        Room room = holders.room();
        if (room == null || token == null || token.isEmpty()) return Read.NONE;
        int boxId = WiredVariableIds.boxIdOf(token);
        String key = token.startsWith(WiredVariableIds.INTERNAL_TOKEN_PREFIX)
                ? token.substring(WiredVariableIds.INTERNAL_TOKEN_PREFIX.length())
                : null;
        if (boxId <= 0 && key == null) return Read.NONE;

        switch (target) {
            case WiredVariableTargets.OFFICIAL_GLOBAL -> {
                if (key != null) {
                    if (!WiredInternalVariableSupport.hasRoomValue(room, key)) return Read.NONE;
                    return new Read(true, WiredInternalVariableSupport.readRoomValue(room, key));
                }
                if (room.getRoomVariableManager() == null
                        || !room.getRoomVariableManager().hasVariable(boxId)) {
                    return Read.NONE;
                }
                WiredVariableDefinitionInfo info = room.getRoomVariableManager().getDefinitionInfo(boxId);
                return new Read(
                        true, valued(info) ? room.getRoomVariableManager().getCurrentValue(boxId) : null);
            }
            case WiredVariableTargets.OFFICIAL_USER -> {
                RoomUnit unit =
                        userSource == WiredSourceUtil.SOURCE_CLICKED_USER ? holders.clickedUnit() : holders.viewer();
                if (unit == null) return Read.NONE;
                if (key != null) {
                    if (!WiredInternalVariableSupport.hasUserValue(room, unit, key)) return Read.NONE;
                    return new Read(true, WiredInternalVariableSupport.readUserValue(room, unit, key));
                }
                int holder = UserVariableHolders.of(room, unit);
                if (holder == 0
                        || room.getUserVariableManager() == null
                        || !room.getUserVariableManager().hasVariable(holder, boxId)) {
                    return Read.NONE;
                }
                WiredVariableDefinitionInfo info = room.getUserVariableManager().getDefinitionInfo(boxId);
                return new Read(
                        true, valued(info) ? room.getUserVariableManager().getCurrentValue(holder, boxId) : null);
            }
            case WiredVariableTargets.OFFICIAL_FURNI -> {
                UserItem item = holders.clickedFurni();
                if (item == null) return Read.NONE;
                if (key != null) {
                    if (!WiredInternalVariableSupport.hasFurniValue(room, item, key)) return Read.NONE;
                    return new Read(true, WiredInternalVariableSupport.readFurniValue(room, item, key));
                }
                if (room.getFurniVariableManager() == null
                        || !room.getFurniVariableManager().hasVariable(item.getId(), boxId)) {
                    return Read.NONE;
                }
                WiredVariableDefinitionInfo info =
                        room.getFurniVariableManager().getDefinitionInfo(boxId);
                return new Read(
                        true,
                        valued(info) ? room.getFurniVariableManager().getCurrentValue(item.getId(), boxId) : null);
            }
            default -> {
                return Read.NONE;
            }
        }
    }

    private static boolean valued(WiredVariableDefinitionInfo info) {
        return info != null && info.hasValue() && !info.isArray();
    }

    /**
     * Whether an active predicate may be saved in a menu (AIR's invalid_predicate): a known mode, a target the menu
     * offers, a variable of the room on that target that needs no running stack, and for a compare a variable with a
     * value, a known comparator and a constant or a valued reference variable.
     */
    static boolean saveable(Room room, int menuType, Predicate predicate) {
        if (!predicate.active()) return true;
        if (predicate.mode() < WiredContextMenuItemData.MODE_EXISTS
                || predicate.mode() > WiredContextMenuItemData.MODE_MATCHES) {
            return false;
        }
        if (!offersTarget(menuType, predicate.target())) return false;
        Boolean valued = variable(room, predicate.target(), predicate.token());
        if (valued == null) return false;
        if (predicate.mode() != WiredContextMenuItemData.MODE_MATCHES) return true;
        if (!valued) return false;
        if (predicate.comparator() < WiredComparison.LESS || predicate.comparator() > WiredComparison.GREATER_EQUAL) {
            return false;
        }
        return switch (predicate.referenceKind()) {
            case WiredContextMenuItemData.REFERENCE_CONSTANT -> true;
            case WiredContextMenuItemData.REFERENCE_VARIABLE -> {
                if (!offersTarget(menuType, predicate.referenceTarget())) yield false;
                yield Boolean.TRUE.equals(variable(room, predicate.referenceTarget(), predicate.referenceToken()));
            }
            default -> false;
        };
    }

    /** The targets a menu offers: user menu global and user, furni menu global, furni and user. */
    static boolean offersTarget(int menuType, int target) {
        return target == WiredVariableTargets.OFFICIAL_GLOBAL
                || target == WiredVariableTargets.OFFICIAL_USER
                || (menuType == WiredContextMenuItemData.MENU_FURNI && target == WiredVariableTargets.OFFICIAL_FURNI);
    }

    /** Whether a variable can be read in a menu: null when it cannot, else whether it has a value. */
    static Boolean variable(Room room, int target, String token) {
        if (room == null || token == null || token.isEmpty()) return null;
        if (token.startsWith(WiredVariableIds.INTERNAL_TOKEN_PREFIX)) {
            String key = token.substring(WiredVariableIds.INTERNAL_TOKEN_PREFIX.length());
            boolean readable =
                    switch (target) {
                        case WiredVariableTargets.OFFICIAL_GLOBAL ->
                            WiredInternalVariableSupport.canUseRoomReference(key);
                        case WiredVariableTargets.OFFICIAL_USER ->
                            WiredInternalVariableSupport.canUseUserReference(key);
                        case WiredVariableTargets.OFFICIAL_FURNI ->
                            WiredInternalVariableSupport.canUseFurniReference(key);
                        default -> false;
                    };
            return readable ? Boolean.TRUE : null;
        }
        int boxId = WiredVariableIds.boxIdOf(token);
        if (boxId <= 0) return null;
        WiredVariableDefinitionInfo info =
                switch (target) {
                    case WiredVariableTargets.OFFICIAL_GLOBAL ->
                        room.getRoomVariableManager() != null
                                ? room.getRoomVariableManager().getDefinitionInfo(boxId)
                                : null;
                    case WiredVariableTargets.OFFICIAL_USER ->
                        room.getUserVariableManager() != null
                                ? room.getUserVariableManager().getDefinitionInfo(boxId)
                                : null;
                    case WiredVariableTargets.OFFICIAL_FURNI ->
                        room.getFurniVariableManager() != null
                                ? room.getFurniVariableManager().getDefinitionInfo(boxId)
                                : null;
                    default -> null;
                };
        if (info == null || info.requiresExecutionContext()) return null;
        return valued(info);
    }
}
