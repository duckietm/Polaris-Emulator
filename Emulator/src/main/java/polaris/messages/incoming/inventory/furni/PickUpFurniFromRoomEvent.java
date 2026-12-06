package polaris.messages.incoming.inventory.furni;

import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.inventory.FurniRooms;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.furni.FurniRoomPickedUpComposer;

/** Polaris' header 10314: takes all of the player's furni back from one room (room id), answered by 10315. */
public class PickUpFurniFromRoomEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 3000;
    }

    @Override
    public void handle() throws Exception {
        int roomId = this.packet.readInt();
        User user = this.client.getUser();
        if (user == null) return;

        GameEnvironment environment = WiredPlatform.gameEnvironment();
        FurniRooms.PickUpResult result = FurniRooms.pickUp(
                FurniRooms.enabled(WiredPlatform.configuration()) && environment != null,
                user.getUserInfo().getId(),
                roomId,
                id -> environment.getRoomManager().loadRoom(id, true));

        this.client.sendResponse(new FurniRoomPickedUpComposer(roomId, result.code(), result.count()));
    }
}
