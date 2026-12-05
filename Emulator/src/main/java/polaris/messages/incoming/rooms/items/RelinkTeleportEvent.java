package polaris.messages.incoming.rooms.items;

import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.TeleportRelinking;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.items.FloorItemUpdateComposer;
import polaris.messages.outgoing.rooms.items.TeleportRelinkResultComposer;

/** Polaris' header 10302: pair a teleport (source item id) with another one (target item id), answered by 10303. */
public class RelinkTeleportEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        Room room = this.currentRoom();
        int sourceId = BuildersClubItemIds.fromWire(room, this.packet.readInt());
        int targetId = BuildersClubItemIds.fromWire(room, this.packet.readInt());
        if (this.client.getUser() == null) return;

        GameEnvironment environment = WiredPlatform.gameEnvironment();
        Database database = WiredPlatform.database();
        int result = TeleportRelinking.relink(
                this.client.getUser(),
                room,
                sourceId,
                targetId,
                environment == null ? null : environment.getRoomManager().getActiveRooms(),
                database == null ? null : database.getDataSource());

        this.client.sendResponse(new TeleportRelinkResultComposer(result));

        // The floor item data carries each teleport's partner: the room sees the new pair.
        if (result == TeleportRelinking.SUCCESS) {
            for (int id : new int[] {sourceId, targetId}) {
                UserItem item = room.getUserItem(id);
                if (item != null) room.sendComposer(new FloorItemUpdateComposer(item).compose());
            }
        }
    }
}
