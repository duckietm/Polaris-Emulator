package polaris.messages.incoming.friends;

import java.util.Optional;
import polaris.Emulator;
import polaris.hotel.rooms.RandomRoomPicker;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.friends.FriendFindingRoomComposer;
import polaris.messages.outgoing.rooms.ForwardToRoomComposer;

public class FindNewFriendsEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        RoomManager rooms = Emulator.getGameEnvironment().getRoomManager();
        Optional<Room> room = RandomRoomPicker.pick(
                rooms.getActiveRooms(), rooms.roomCategoriesForUser(this.client.getUser()), this.client.getUser());

        if (room.isEmpty()) {
            this.client.sendResponse(new FriendFindingRoomComposer(FriendFindingRoomComposer.NO_ROOM_FOUND));
            return;
        }

        this.client.sendResponse(new FriendFindingRoomComposer(FriendFindingRoomComposer.ROOM_FOUND));
        this.client.sendResponse(new ForwardToRoomComposer(room.get().getId()));
    }
}
