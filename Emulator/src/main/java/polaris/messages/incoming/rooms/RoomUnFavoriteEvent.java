package polaris.messages.incoming.rooms;

import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.FavoriteRoomChangedComposer;

public class RoomUnFavoriteEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();

        if (roomId <= 0) return;

        // A favourite is removed whether or not its room is loaded (or still exists).
        if (this.client.getUser().getUserStats().hasFavoriteRoom(roomId)) {
            this.client.getUser().getUserStats().removeFavoriteRoom(roomId);
        }

        this.client.sendResponse(new FavoriteRoomChangedComposer(roomId, false));
    }
}
