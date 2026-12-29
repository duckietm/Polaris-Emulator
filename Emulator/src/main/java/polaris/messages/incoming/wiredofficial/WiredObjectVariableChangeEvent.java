package polaris.messages.incoming.wiredofficial;

import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.WiredObjectInspection;
import polaris.hotel.rooms.WiredObjectVariableWrites;
import polaris.hotel.wired.WiredVariableChangeOrigin;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wired.WiredMenuErrorComposer;
import polaris.messages.outgoing.wired.WiredVariablesForObjectComposer;

/**
 * Official inspection tab change (3978) of one variable of a furni, a user or the room: set its value (action 0),
 * give the object the variable (1) or take it away (2). Answered by the object's values as they then are, and
 * before them by {@link #CHANGE_REFUSED} when nothing could be changed.
 */
public class WiredObjectVariableChangeEvent extends MessageHandler {
    /** Our own wired menu error, which the official client reads silently. */
    public static final int CHANGE_REFUSED = 100;

    @Override
    public void handle() throws Exception {
        int type = this.packet.readInt();
        Room room = currentRoom();
        if (room == null) {
            return;
        }

        int objectId =
                BuildersClubItemIds.fromWire(room, this.packet.readInt(), type == WiredObjectInspection.TYPE_FURNI);
        String variableId = this.packet.readString();
        int value = this.packet.readInt();
        int action = this.packet.readInt();
        boolean changed = false;

        if (room.canModifyWired(this.client.getUser())) {
            int previousOrigin = WiredVariableChangeOrigin.enter(WiredVariableChangeOrigin.CREATOR_TOOLS);
            try {
                changed = WiredObjectVariableWrites.apply(room, type, objectId, variableId, value, action);
            } finally {
                WiredVariableChangeOrigin.exit(previousOrigin);
            }
        }

        if (!changed) {
            this.client.sendResponse(new WiredMenuErrorComposer(CHANGE_REFUSED));
        }

        WiredObjectInspection inspection = room.canInspectWired(this.client.getUser())
                ? WiredObjectInspection.inspect(room, type, objectId)
                : null;
        if (inspection != null) {
            this.client.sendResponse(new WiredVariablesForObjectComposer(inspection));
        }
    }

    @Override
    public int getRatelimit() {
        return 150;
    }
}
