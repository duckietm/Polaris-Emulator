package polaris.messages.incoming.rooms;

import polaris.Emulator;
import polaris.hotel.rooms.Room;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.FavoriteRoomChangedComposer;

public class RoomFavoriteEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();

        // loadRoom: a room nobody is in (and whose owner is offline) is not held in memory, and getRoom would leave
        // the star dead for it.
        Room room = Emulator.getGameEnvironment().getRoomManager().loadRoom(roomId);

        boolean added = true;
        if (room != null) {
            if (this.client.getUser().getUserStats().hasFavoriteRoom(roomId)) {
                this.client.getUser().getUserStats().removeFavoriteRoom(roomId);
                added = false;
            } else {
                if (!this.client.getUser().getUserStats().addFavoriteRoom(roomId)) {
                    return;
                }
            }

            this.client.sendResponse(new FavoriteRoomChangedComposer(roomId, added));
        }
    }
}
