package polaris.messages.incoming.navigator;

import java.util.Optional;
import polaris.Emulator;
import polaris.hotel.rooms.RandomRoomPicker;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomManager;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.friends.FriendFindingRoomComposer;
import polaris.messages.outgoing.rooms.ForwardToRoomComposer;
import polaris.messages.outgoing.users.UserHomeRoomComposer;

public class NewNavigatorActionEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        String data = this.packet.readString();

        if (data.equals("random_friending_room")) {
            RoomManager rooms = Emulator.getGameEnvironment().getRoomManager();
            Optional<Room> room = RandomRoomPicker.pick(
                    rooms.getActiveRooms(), rooms.roomCategoriesForUser(this.client.getUser()), this.client.getUser());
            this.client.sendResponse(
                    room.isPresent()
                            ? new ForwardToRoomComposer(room.get().getId())
                            : new FriendFindingRoomComposer(FriendFindingRoomComposer.NO_ROOM_FOUND));
        } else if (data.equalsIgnoreCase("predefined_noob_lobby")) {
            this.client.sendResponse(
                    new ForwardToRoomComposer(Emulator.getConfig().getInt("hotel.room.nooblobby")));
        } else {
            this.client.sendResponse(new UserHomeRoomComposer(
                    this.client.getUser().getUserInfo().getHomeRoom(),
                    this.client.getUser().getUserInfo().getHomeRoom()));
        }
    }
}
