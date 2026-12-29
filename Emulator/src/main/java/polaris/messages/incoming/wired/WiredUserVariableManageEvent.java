package polaris.messages.incoming.wired;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.variables.RoomWiredArrayWrites;
import polaris.hotel.rooms.variables.RoomWiredVariableWrites;
import polaris.hotel.wired.WiredVariableChangeOrigin;
import polaris.hotel.wired.WiredVariableClearPolicy;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wired.WiredMenuErrorComposer;

public class WiredUserVariableManageEvent extends MessageHandler {
    private static final int ACTION_REMOVE = 1;
    private static final int ACTION_CLEAR_ALL = 2;

    @Override
    public void handle() throws Exception {
        // Every write below is a creator-tool write, whatever the manager it lands in. The packet
        // is read here, in handle(), where the packet-contract catalogue looks for it.
        int previousOrigin = WiredVariableChangeOrigin.enter(WiredVariableChangeOrigin.CREATOR_TOOLS);
        try {
            Room room = currentRoom();

            if (room == null) {
                return;
            }

            if (!room.canModifyWired(this.client.getUser())) {
                room.getRoomVariableManager().sendSnapshot(this.client.getUser());
                return;
            }

            if (this.packet.bytesAvailable() < 20) {
                room.getRoomVariableManager().sendSnapshot(this.client.getUser());
                return;
            }

            int action = this.packet.readInt();
            int targetType = this.packet.readInt();
            int targetId = BuildersClubItemIds.fromWire(
                    room, this.packet.readInt(), targetType == RoomWiredVariableWrites.TARGET_FURNI);
            int definitionItemId = this.packet.readInt();
            int value = this.packet.readInt();

            if (action == ACTION_CLEAR_ALL) {
                // Reaches holders who are not in the room, so the policy is stricter than wired rights.
                if (WiredVariableClearPolicy.canClear(room, this.client.getUser(), definitionItemId)) {
                    RoomWiredVariableWrites.clearAll(room, targetType, definitionItemId);
                } else {
                    this.client.sendResponse(new WiredMenuErrorComposer(WiredMenuErrorComposer.NOT_VARIABLE_OWNER));
                }
                room.getRoomVariableManager().sendSnapshot(this.client.getUser());
                return;
            }

            if (RoomWiredArrayWrites.manage(room, action == ACTION_REMOVE, targetType, targetId, definitionItemId)
                    .isPresent()) {
                room.getRoomVariableManager().sendSnapshot(this.client.getUser());
                return;
            }

            if (action == ACTION_REMOVE) {
                if (targetType == RoomWiredVariableWrites.TARGET_FURNI
                        || targetType == RoomWiredVariableWrites.TARGET_ROOM
                        || RoomWiredVariableWrites.mayManageUser(
                                room, this.client.getUser(), targetId, definitionItemId)) {
                    RoomWiredVariableWrites.remove(room, targetType, targetId, definitionItemId);
                } else {
                    this.client.sendResponse(new WiredMenuErrorComposer(WiredMenuErrorComposer.NOT_VARIABLE_OWNER));
                }
            } else {
                RoomWiredVariableWrites.assign(room, targetType, targetId, definitionItemId, value);
            }

            room.getRoomVariableManager().sendSnapshot(this.client.getUser());
        } finally {
            WiredVariableChangeOrigin.exit(previousOrigin);
        }
    }

    @Override
    public int getRatelimit() {
        return 150;
    }
}
