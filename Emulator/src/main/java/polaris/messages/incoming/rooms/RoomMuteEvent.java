package polaris.messages.incoming.rooms;

import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.RoomMutedComposer;

public class RoomMuteEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();

        if (room == null || !mayMuteAll(room, this.client.getUser())) return;

        room.setMuted(!room.isMuted());
        room.sendComposer(new RoomMutedComposer(room).compose());
    }

    /** The owner and everybody with rights, the same rule as the room details send (canMute). */
    static boolean mayMuteAll(Room room, User user) {
        return room.isOwner(user) || room.hasRights(user);
    }
}
