package polaris.messages.incoming.rooms.items;

import polaris.Emulator;
import polaris.hotel.items.interactions.InteractionMannequin;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;

public class MannequinSaveLookEvent extends MessageHandler {
    /** AIR's rule: the room's owner, staff who act as one, and anybody with rights in the room dress a mannequin. */
    static boolean mayDress(Room room, User user) {
        return room.isOwner(user) || MoodLightTurnOnEvent.mayControl(room, user);
    }

    @Override
    public void handle() throws Exception {
        User user = this.client.getUser();
        Room room = user.getUserInfo().getCurrentRoom();

        if (room == null || !mayDress(room, user)) return;

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        UserItem item = room.getUserItem(itemId);
        // Only a mannequin takes a look: other furni read their extradata as a number or a state.
        if (!(item instanceof InteractionMannequin)) return;

        String[] data = item.getExtradata().split(":");
        String look = InteractionMannequin.clothesOf(user.getUserInfo().getLook());

        if (data.length == 3) {
            item.setExtradata(user.getUserInfo().getGender().name().toLowerCase() + ":" + look + ":" + data[2]);
        } else {
            item.setExtradata(user.getUserInfo().getGender().name().toLowerCase() + ":" + look + ":"
                    + user.getUserInfo().getUsername() + "'s look.");
        }

        item.needsUpdate(true);
        Emulator.getThreading().run(item);
        room.updateItem(item);
    }
}
