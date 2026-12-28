package polaris.messages.incoming.rooms.items;

import polaris.Emulator;
import polaris.hotel.items.interactions.InteractionMannequin;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;

public class MannequinSaveNameEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null || !MannequinSaveLookEvent.mayDress(room, this.client.getUser())) return;

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        UserItem item = room.getUserItem(itemId);
        // Only a mannequin takes a look: other furni read their extradata as a number or a state.
        if (!(item instanceof InteractionMannequin)) return;

        // The extradata is "gender:look:name": a ':' in the name used to split it into a fourth part, so the
        // mannequin lost its look and the next name save wrote the renamer's look over it.
        String name = RoomItemInputGuard.trimToMax(this.packet.readString(), 32).replace(":", "");

        if (name.length() < 3 || name.length() > 15) {
            name = Emulator.getTexts().getValue("hotel.mannequin.name.default", "My look");
        }

        item.setExtradata(renamedExtradata(
                item.getExtradata(),
                this.client.getUser().getUserInfo().getGender().name().toUpperCase(),
                this.client.getUser().getUserInfo().getLook(),
                name));
        item.needsUpdate(true);
        Emulator.getThreading().run(item);
        room.updateItem(item);
    }

    /**
     * The mannequin's extradata with a new name. A saved look keeps the gender it was saved for: the renamer's own
     * gender used to replace it, so a female look on a mannequin renamed by a male player was drawn as a male one.
     */
    static String renamedExtradata(String stored, String renamerGender, String renamerLook, String name) {
        String[] data = stored == null ? new String[0] : stored.split(":");
        if (data.length == 3) {
            return data[0] + ":" + data[1] + ":" + name;
        }
        return renamerGender + ":" + InteractionMannequin.clothesOf(renamerLook) + ":" + name;
    }
}
