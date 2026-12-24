package polaris.messages.incoming.rooms;

import polaris.Emulator;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.RoomHeightMapComposer;
import polaris.messages.outgoing.rooms.RoomRelativeMapComposer;

/**
 * The client asks for the room it is entering. A client that reconnected and kept its room open enters nothing: it asks
 * the same to hear what changed in the meantime.
 */
public class RequestRoomHeightmapEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        RoomManager rooms = Emulator.getGameEnvironment().getRoomManager();
        if (this.client.getUser().getUserInfo().getLoadingRoom() > 0) {
            Room room = rooms.loadRoom(this.client.getUser().getUserInfo().getLoadingRoom());

            if (room != null) {
                // If room is loading in background, wait for it to complete
                if (room.isLoadingInProgress()) {
                    room.waitForLoad();
                }

                if (room.getLayout() != null) {
                    this.client.sendResponse(new RoomRelativeMapComposer(room));

                    this.client.sendResponse(new RoomHeightMapComposer(room));

                    rooms.enterRoom(this.client.getUser(), room);
                }
            }
            return;
        }

        Room currentRoom = this.client.getUser().getUserInfo().getCurrentRoom();
        if (currentRoom != null && this.client.takeRoomCatchUp()) {
            rooms.resendRoom(this.client.getUser(), currentRoom);
        }
    }
}
