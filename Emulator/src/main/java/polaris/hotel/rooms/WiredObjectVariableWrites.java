package polaris.hotel.rooms;

import polaris.hotel.rooms.variables.RoomWiredArrayWrites;
import polaris.hotel.rooms.variables.RoomWiredVariableCatalog;
import polaris.hotel.rooms.variables.RoomWiredVariableWrites;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredInternalVariableSupport;

/**
 * The changes of the wired menu's inspection tab on one furni, user or the room: set a value, give a variable or
 * take it away, for the variables of the room's boxes and the built-in ones alike. The object is named as in
 * {@link WiredObjectInspection} and the variable by its id there. Callers check the editor's wired rights and set
 * the change origin.
 */
public final class WiredObjectVariableWrites {
    public static final int ACTION_SET = 0;
    public static final int ACTION_CREATE = 1;
    public static final int ACTION_DELETE = 2;

    private static final String HAS_RIGHTS = "@has_rights";
    private static final String CAN_MOVE_FREELY = "@can_move_freely";

    private WiredObjectVariableWrites() {}

    /** Applies one change; false when the object, its variable or the variable's flags do not allow it. */
    public static boolean apply(Room room, int type, int objectId, String variableId, int value, int action) {
        if (variableId == null || action < ACTION_SET || action > ACTION_DELETE) {
            return false;
        }

        WiredObjectInspection inspection = WiredObjectInspection.inspect(room, type, objectId);
        if (inspection == null) {
            return false;
        }

        Integer current = inspection.getValues().get(variableId);
        if ((current != null) == (action == ACTION_CREATE)) {
            return false;
        }

        int definitionItemId = RoomWiredVariableCatalog.definitionIdOf(variableId);
        if (definitionItemId > 0) {
            return applyToBox(room, type, objectId, variableId, definitionItemId, current, value, action);
        }

        String key = writableKey(type, variableId, action);
        if (key == null) {
            return false;
        }

        return switch (type) {
            case WiredObjectInspection.TYPE_FURNI -> applyToFurni(room, room.getUserItem(objectId), key, value, action);
            case WiredObjectInspection.TYPE_USER ->
                applyToUser(room, WiredObjectInspection.unitByRoomIndex(room, objectId), key, value, action);
            default -> action == ACTION_SET && WiredInternalVariableSupport.writeRoomValue(room, key, value);
        };
    }

    private static boolean applyToBox(
            Room room,
            int type,
            int objectId,
            String variableId,
            int definitionItemId,
            Integer current,
            int value,
            int action) {
        int target;
        int holder;
        switch (type) {
            case WiredObjectInspection.TYPE_FURNI -> {
                target = RoomWiredVariableWrites.TARGET_FURNI;
                holder = objectId;
            }
            case WiredObjectInspection.TYPE_USER -> {
                target = RoomWiredVariableWrites.TARGET_USER;
                holder = UserVariableHolders.of(room, WiredObjectInspection.unitByRoomIndex(room, objectId));
            }
            default -> {
                target = RoomWiredVariableWrites.TARGET_ROOM;
                holder = room.getId();
            }
        }
        if (RoomWiredVariableCatalog.targetOf(variableId) != catalogTarget(type)) {
            return false;
        }

        if (action == ACTION_SET) {
            RoomWiredVariableCatalog.Variable variable = RoomWiredVariableCatalog.byId(
                            RoomWiredVariableCatalog.variables(room))
                    .get(variableId);
            if (variable == null || !variable.hasValue() || !variable.canWriteValue()) {
                return false;
            }
            return current == value || RoomWiredVariableWrites.update(room, target, holder, definitionItemId, value);
        }

        boolean remove = action == ACTION_DELETE;
        return RoomWiredArrayWrites.manage(room, remove, target, holder, definitionItemId)
                .orElseGet(() -> remove
                        ? RoomWiredVariableWrites.remove(room, target, holder, definitionItemId)
                        : RoomWiredVariableWrites.assign(room, target, holder, definitionItemId, value));
    }

    private static int catalogTarget(int type) {
        return switch (type) {
            case WiredObjectInspection.TYPE_FURNI -> RoomWiredVariableCatalog.TARGET_FURNI;
            case WiredObjectInspection.TYPE_USER -> RoomWiredVariableCatalog.TARGET_USER;
            default -> RoomWiredVariableCatalog.TARGET_ROOM;
        };
    }

    /** Our key of a built-in variable the action may change on this kind of object, or null. */
    private static String writableKey(int type, String variableId, int action) {
        RoomWiredInternalVariables.Row row = RoomWiredInternalVariables.byId(variableId);
        if (row != null) {
            int target = type == WiredObjectInspection.TYPE_ROOM
                    ? RoomWiredVariableCatalog.TARGET_GLOBAL
                    : catalogTarget(type);
            boolean allowed = action == ACTION_SET
                    ? RoomWiredInternalVariables.canWrite(row)
                    : RoomWiredInternalVariables.canCreateAndDelete(row);
            return row.target() == target && allowed ? row.key() : null;
        }

        boolean extra = action == ACTION_SET
                && (type == WiredObjectInspection.TYPE_FURNI && WiredObjectInspection.FURNI_EXTRAS.contains(variableId)
                        || type == WiredObjectInspection.TYPE_USER
                                && WiredObjectInspection.USER_EXTRAS.contains(variableId));
        return extra ? variableId : null;
    }

    private static boolean applyToFurni(Room room, UserItem item, String key, int value, int action) {
        if (action == ACTION_SET) {
            return WiredInternalVariableSupport.writeFurniValue(room, item, key, value);
        }
        return CAN_MOVE_FREELY.equals(key)
                && room.getWiredRuntime() != null
                && room.getWiredRuntime().setMovesFreely(item, action == ACTION_CREATE);
    }

    private static boolean applyToUser(Room room, RoomUnit unit, String key, int value, int action) {
        if (action == ACTION_SET || (action == ACTION_CREATE && !HAS_RIGHTS.equals(key))) {
            return WiredInternalVariableSupport.writeUserValue(room, unit, key, value);
        }
        if (!HAS_RIGHTS.equals(key)) {
            return WiredInternalVariableSupport.writeUserValue(room, unit, key, 0);
        }

        User user = room.getUser(unit);
        if (user == null || user.getUserInfo() == null) {
            return false;
        }

        Integer previous = WiredInternalVariableSupport.readUserValue(room, unit, HAS_RIGHTS);
        if (action == ACTION_CREATE) {
            room.giveRights(user.getUserInfo().getId());
        } else {
            room.removeRights(user.getUserInfo().getId());
        }
        Integer now = WiredInternalVariableSupport.readUserValue(room, unit, HAS_RIGHTS);
        WiredInternalVariableSupport.emitUserChange(room, unit, HAS_RIGHTS, previous, now);
        return now != null && !now.equals(previous);
    }
}
