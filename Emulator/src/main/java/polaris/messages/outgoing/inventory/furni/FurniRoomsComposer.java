package polaris.messages.outgoing.inventory.furni;

import java.util.List;
import polaris.hotel.users.inventory.FurniRooms;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/** Polaris' header 10313: the rooms that hold the player's furni, with the room owner and the furni count. */
public class FurniRoomsComposer extends MessageComposer {
    private final List<FurniRooms.FurniRoom> rooms;

    public FurniRoomsComposer(List<FurniRooms.FurniRoom> rooms) {
        this.rooms = rooms == null ? List.of() : List.copyOf(rooms);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.FurniRoomsComposer);
        this.response.appendInt(this.rooms.size());

        for (FurniRooms.FurniRoom room : this.rooms) {
            this.response.appendInt(room.roomId());
            this.response.appendString(room.roomName() == null ? "" : room.roomName());
            this.response.appendString(room.ownerName() == null ? "" : room.ownerName());
            this.response.appendInt(room.furniCount());
        }

        return this.response;
    }
}
