package polaris.hotel.rooms.variables;

import java.util.Optional;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.arrays.WiredArrayChange;
import polaris.hotel.wired.arrays.WiredArrayDefinitionSupport;
import polaris.hotel.wired.arrays.WiredArrayStructuralOperation;
import polaris.hotel.wired.arrays.WiredArrayVariableDefinition;
import polaris.hotel.wired.arrays.WiredArrayVariableType;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;

/**
 * Giving and taking an array variable from the wired creator tools: the holder starts with an empty array, or an
 * array it had is emptied. Callers set the change origin.
 */
public final class RoomWiredArrayWrites {
    private RoomWiredArrayWrites() {}

    /** Whether the holder's array changed; empty when the variable is no array. */
    public static Optional<Boolean> manage(
            Room room, boolean remove, int targetType, int targetId, int definitionItemId) {
        int arrayType = WiredArrayVariableType.USER.code();
        if (targetType == RoomWiredVariableWrites.TARGET_FURNI) {
            arrayType = WiredArrayVariableType.FURNI.code();
        } else if (targetType == RoomWiredVariableWrites.TARGET_ROOM) {
            arrayType = WiredArrayVariableType.ROOM.code();
        }
        WiredArrayVariableDefinition definition =
                WiredArrayDefinitionSupport.resolve(room, arrayType, definitionItemId);
        if (definition == null || !definition.isArray()) return Optional.empty();

        int ownerId;
        User user = null;
        UserItem item = null;
        if (definition.getArrayVariableType() == WiredArrayVariableType.ROOM) {
            ownerId = definition.getArrayStorageRoomId(room.getId());
        } else if (definition.getArrayVariableType() == WiredArrayVariableType.FURNI) {
            item = room.getUserItem(targetId);
            if (item == null) return Optional.of(false);
            ownerId = item.getId();
        } else {
            user = room.getUser(targetId);
            if (user == null || user.getUserInfo() == null) return Optional.of(false);
            ownerId = user.getUserInfo().getId();
        }

        var outcome = remove ? null : room.getArrayVariableManager().give(definition, ownerId, true);
        boolean changed = remove ? room.getArrayVariableManager().remove(definition, ownerId) : outcome.changed();
        if (!changed) return Optional.of(false);

        WiredEvent.Builder event = WiredEvent.builder(WiredEvent.Type.VARIABLE_CHANGED, room)
                .actor(user == null ? null : user.getRoomUnit())
                .sourceItem(item)
                .variableTargetType(targetType)
                .variableDefinitionItemId(definition.getId());
        if (remove) event.variableDeleted(true);
        else if (outcome.previousValue() == null)
            event.arrayChange(WiredArrayChange.created()).variableCreated(true);
        else
            event.arrayChange(WiredArrayChange.structural(
                    WiredArrayStructuralOperation.CLEAR,
                    0,
                    0,
                    outcome.previousValue().getLengthForCondition(),
                    0));
        WiredManager.handleEvent(event.build());
        return Optional.of(true);
    }
}
