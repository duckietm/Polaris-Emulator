package polaris.messages.incoming.rooms.items.jukebox;

import polaris.hotel.items.interactions.InteractionMusicDisc;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.incoming.rooms.items.RoomItemInputGuard;

public class JukeBoxAddSoundTrackEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();
        if (room == null || !room.hasRights(this.client.getUser())) return;

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        this.packet.readInt(); // slotId

        if (!RoomItemInputGuard.isPositiveId(itemId)) return;

        User user = this.client.getUser();

        if (user != null && room.getTraxManager().mayChangePlaylist(user)) {
            UserItem item = user.getInventory().getItemsComponent().getUserItem(itemId);

            // A rented disc is not taken: when its rent ends it is deleted from the inventory it is not in, and the
            // jukebox kept playing it and handed it back on removal.
            if (item instanceof InteractionMusicDisc disc && item.getRoomId() == 0 && !item.hasRentPeriod()) {
                room.getTraxManager().addSong(disc, user);
            }
        }
    }
}
