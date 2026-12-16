package polaris.messages.incoming.modtool;

import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.modtool.UserClassificationComposer;

/** ":anew" (ambassadors) and ":uc &lt;class&gt;" (staff): the classified users of the room the sender is in. */
public class RoomUsersClassificationEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        String wanted = this.packet.readString();

        if (!this.client.getUser().hasPermission(Permission.ACC_SUPPORTTOOL)
                && !this.client.getUser().hasPermission(Permission.ACC_AMBASSADOR)) return;

        Room room = this.client.getUser().getUserInfo().getCurrentRoom();

        if (room == null) return;

        this.client.sendResponse(new UserClassificationComposer(
                UserClassification.classify(room.getUsers(), wanted, UserClassification.now())));
    }
}
