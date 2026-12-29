package polaris.hotel.rooms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import polaris.hotel.items.interactions.InteractionWired;
import polaris.hotel.rooms.variables.RoomFurniVariableManager;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.rooms.variables.RoomVariableManager;
import polaris.hotel.rooms.variables.RoomWiredVariableCatalog;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredInternalVariableSupport;

/**
 * One object's wired variable values for the inspection tab, as the official {@code WiredObjectInspectionData}:
 * a furni (by item id), a user (by room index) or the room, its variable values keyed by the same string ids as
 * {@link RoomWiredVariableCatalog}, and for a furni the wired boxes that pick it.
 */
public final class WiredObjectInspection {
    public static final int TYPE_FURNI = 0;
    public static final int TYPE_USER = 1;
    public static final int TYPE_ROOM = -10;

    /** The built-in variables our engine has beyond Habbo's list, by target. */
    static final List<String> FURNI_EXTRAS = List.of("@opacity", "@gravity");

    static final List<String> USER_EXTRAS = List.of("@player_score");
    static final List<String> ROOM_EXTRAS = List.of("@timezone_server");

    private final int type;
    private final int objectId;
    private final Map<String, Integer> values;
    private final List<Integer> configuredInWireds;

    WiredObjectInspection(int type, int objectId, Map<String, Integer> values, List<Integer> configuredInWireds) {
        this.type = type;
        this.objectId = objectId;
        this.values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
        this.configuredInWireds = List.copyOf(configuredInWireds);
    }

    public int getType() {
        return this.type;
    }

    /** The furni's item id or the user's room index; 0 for the room. */
    public int getObjectId() {
        return this.objectId;
    }

    public Map<String, Integer> getValues() {
        return this.values;
    }

    /** Ids of the wired boxes that pick the furni; empty for a user or the room. */
    public List<Integer> getConfiguredInWireds() {
        return this.configuredInWireds;
    }

    /** The values of the object, or null when the room holds no such object. */
    public static WiredObjectInspection inspect(Room room, int type, int objectId) {
        if (room == null) {
            return null;
        }
        if (type == TYPE_FURNI) {
            UserItem item = room.getUserItem(objectId);
            if (item == null) {
                return null;
            }
            Map<String, Integer> values = furniValues(room, objectId);
            addBuiltIns(
                    values,
                    RoomWiredVariableCatalog.TARGET_FURNI,
                    FURNI_EXTRAS,
                    key -> WiredInternalVariableSupport.hasFurniValue(room, item, key),
                    key -> WiredInternalVariableSupport.readFurniValue(room, item, key));
            return new WiredObjectInspection(type, objectId, values, configuredInWireds(room, objectId));
        }
        if (type == TYPE_USER) {
            RoomUnit unit = unitByRoomIndex(room, objectId);
            int key = UserVariableHolders.of(room, unit);
            if (key == 0) {
                return null;
            }
            Map<String, Integer> values = userValues(room, key);
            addBuiltIns(
                    values,
                    RoomWiredVariableCatalog.TARGET_USER,
                    USER_EXTRAS,
                    name -> hasUserValue(room, unit, name),
                    name -> WiredInternalVariableSupport.readUserValue(room, unit, name));
            return new WiredObjectInspection(type, objectId, values, List.of());
        }
        if (type == TYPE_ROOM) {
            Map<String, Integer> values = roomValues(room);
            addBuiltIns(
                    values,
                    RoomWiredVariableCatalog.TARGET_GLOBAL,
                    ROOM_EXTRAS,
                    key -> WiredInternalVariableSupport.hasRoomValue(room, key),
                    key -> WiredInternalVariableSupport.readRoomValue(room, key));
            return new WiredObjectInspection(type, 0, values, List.of());
        }
        return null;
    }

    /**
     * As the wired engine answers it, but the tab asks twice a second, so the two flags that look a group member up
     * in the database are read from the level the user holds in the room and from the room's short group admin cache.
     */
    private static boolean hasUserValue(Room room, RoomUnit unit, String key) {
        User user = room.getUser(unit);
        return switch (key) {
            case "@has_rights" -> user != null && room.hasRights(user);
            case "@is_group_admin" -> user != null && RoomWiredAccessService.isRoomGroupAdmin(room, user);
            default -> WiredInternalVariableSupport.hasUserValue(room, unit, key);
        };
    }

    /**
     * Adds the built-in variables the object holds: Habbo's own under their official id, and the ones only our
     * engine has under their name. A flag without a value is there with 0, as a box variable without one.
     */
    private static void addBuiltIns(
            Map<String, Integer> values,
            int target,
            List<String> extras,
            Predicate<String> has,
            Function<String, Integer> read) {
        for (RoomWiredInternalVariables.Row row : RoomWiredInternalVariables.officialRows()) {
            if (row.target() == target && RoomWiredInternalVariables.isSupported(row) && has.test(row.key())) {
                Integer value = row.hasValue() ? read.apply(row.key()) : null;
                values.put(row.id(), value != null ? value : 0);
            }
        }
        for (String key : extras) {
            Integer value = has.test(key) ? read.apply(key) : null;
            if (value != null) {
                values.put(key, value);
            }
        }
    }

    private static Map<String, Integer> furniValues(Room room, int furniId) {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (RoomFurniVariableManager.FurniAssignmentsEntry furni :
                room.getFurniVariableManager().createSnapshot().getFurnis()) {
            if (furni.getFurniId() != furniId) {
                continue;
            }
            for (RoomFurniVariableManager.AssignmentEntry assignment : furni.getAssignments()) {
                values.put(
                        RoomWiredVariableCatalog.variableId(
                                RoomWiredVariableCatalog.TARGET_FURNI, assignment.getVariableItemId()),
                        assignment.hasValue() ? assignment.getValue() : 0);
            }
        }
        return values;
    }

    private static Map<String, Integer> userValues(Room room, int holderKey) {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (RoomUserVariableManager.UserAssignmentsEntry user :
                room.getUserVariableManager().createSnapshot().getUsers()) {
            if (user.getUserId() != holderKey) {
                continue;
            }
            for (RoomUserVariableManager.AssignmentEntry assignment : user.getAssignments()) {
                values.put(
                        RoomWiredVariableCatalog.variableId(
                                RoomWiredVariableCatalog.TARGET_USER, assignment.getVariableItemId()),
                        assignment.hasValue() ? assignment.getValue() : 0);
            }
        }
        return values;
    }

    private static Map<String, Integer> roomValues(Room room) {
        Map<String, Integer> values = new LinkedHashMap<>();
        for (RoomVariableManager.AssignmentEntry assignment :
                room.getRoomVariableManager().createSnapshot().getAssignments()) {
            if (!assignment.hasValue()) {
                continue;
            }
            values.put(
                    RoomWiredVariableCatalog.variableId(
                            RoomWiredVariableCatalog.TARGET_ROOM, assignment.getVariableItemId()),
                    assignment.getValue());
        }
        return values;
    }

    static RoomUnit unitByRoomIndex(Room room, int roomIndex) {
        for (RoomUnit unit : room.getRoomUnits()) {
            if (unit != null && unit.getId() == roomIndex) {
                return unit;
            }
        }
        return null;
    }

    /** The wired boxes whose stored picks ({@code itemIds} in their saved data) include the furni. */
    static List<Integer> configuredInWireds(Room room, int furniId) {
        List<Integer> boxes = new ArrayList<>();
        RoomSpecialTypes types = room.getRoomSpecialTypes();
        if (types == null) {
            return boxes;
        }
        List<Collection<? extends InteractionWired>> groups =
                List.of(types.getTriggers(), types.getConditions(), types.getEffects(), types.getExtras());
        for (Collection<? extends InteractionWired> group : groups) {
            for (InteractionWired box : group) {
                if (box != null && picks(box.getWiredData(), furniId)) {
                    boxes.add(box.getId());
                }
            }
        }
        Collections.sort(boxes);
        return boxes;
    }

    /** Whether saved wired data (JSON) lists the furni among its {@code itemIds}. */
    static boolean picks(String wiredData, int furniId) {
        if (wiredData == null || !wiredData.startsWith("{")) {
            return false;
        }
        try {
            JsonElement parsed = JsonParser.parseString(wiredData);
            if (!parsed.isJsonObject()) {
                return false;
            }
            JsonObject data = parsed.getAsJsonObject();
            if (!data.has("itemIds") || !data.get("itemIds").isJsonArray()) {
                return false;
            }
            JsonArray ids = data.getAsJsonArray("itemIds");
            for (JsonElement id : ids) {
                if (id.isJsonPrimitive() && id.getAsJsonPrimitive().isNumber() && id.getAsInt() == furniId) {
                    return true;
                }
            }
        } catch (RuntimeException _) {
            return false;
        }
        return false;
    }
}
