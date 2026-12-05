package polaris.messages.incoming.inventory.furni;

import java.util.List;
import polaris.WiredPlatform;
import polaris.database.Database;
import polaris.hotel.users.User;
import polaris.hotel.users.inventory.FurniRooms;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.inventory.furni.FurniRoomsComposer;

/** Polaris' header 10312: which rooms hold the player's furni, answered by 10313 (empty while off). */
public class GetFurniRoomsEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        if (user == null) return;

        Database database = WiredPlatform.database();
        List<FurniRooms.FurniRoom> rooms = FurniRooms.enabled(WiredPlatform.configuration())
                ? FurniRooms.load(
                        database == null ? null : database.getDataSource(),
                        user.getUserInfo().getId())
                : List.of();

        this.client.sendResponse(new FurniRoomsComposer(rooms));
    }
}
