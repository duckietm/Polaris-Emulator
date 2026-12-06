package polaris.messages.incoming.collectibles;

import java.util.List;
import java.util.Optional;
import polaris.hotel.collectibles.CollectiblesRuntime;
import polaris.hotel.collectibles.CollectiblesService;
import polaris.hotel.collectibles.CollectiblesSettings;
import polaris.hotel.collectibles.WornCollectibles;
import polaris.hotel.collectibles.WornCollectibles.Worn;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.collectibles.WornCollectiblesComposer;

/**
 * Polaris' header 10304: the collectibles a user in the room wears (room unit id), for their infostand. Answered by
 * 10305 while collectibles are on, also with an empty list, so the client can tell "none" from "not asked".
 */
public class GetWornCollectiblesEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int roomUnitId = this.packet.readInt();
        Room room = this.currentRoom();
        if (room == null) return;

        CollectiblesSettings settings = CollectiblesSupport.settings();
        CollectiblesService service = CollectiblesSupport.service(settings);
        if (service == null) return;

        User target = room.getUserByRoomUnitId(roomUnitId);
        if (target == null || target.getUserInfo() == null) return;

        int userId = target.getUserInfo().getId();
        String look = target.getUserInfo().getLook();
        List<Worn> worn = WornCollectibles.list(
                service.owned(userId),
                service.products(),
                settings.avatarsActive() ? service.avatars().worn(userId, look) : Optional.empty(),
                look,
                CollectiblesRuntime::baseItem);

        this.client.sendResponse(new WornCollectiblesComposer(roomUnitId, worn));
    }
}
