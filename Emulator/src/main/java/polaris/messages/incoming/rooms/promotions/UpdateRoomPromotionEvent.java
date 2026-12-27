package polaris.messages.incoming.rooms.promotions;

import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.permissions.Permission;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPromotion;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.navigator.CanCreateEventComposer;
import polaris.messages.outgoing.rooms.promotions.RoomAdErrorComposer;
import polaris.messages.outgoing.rooms.promotions.RoomEventCancelComposer;
import polaris.messages.outgoing.rooms.promotions.RoomPromotionMessageComposer;

public class UpdateRoomPromotionEvent extends MessageHandler {

    @Override
    public void handle() throws Exception {

        int id = this.packet.readInt();
        String sentName = this.packet.readString();
        String sentDescription = this.packet.readString();
        Room room = environment().getRoomManager().getRoom(id);

        // A refusal used to be silence. The client has a sentence for each of these.
        if (room == null) {
            this.client.sendResponse(new CanCreateEventComposer(CanCreateEventComposer.ERROR_NOT_IN_GUEST_ROOM));
            return;
        }

        if (room.getOwnerId() != this.client.getUser().getUserInfo().getId()
                && !this.client.getUser().hasPermission(Permission.ACC_ANYROOMOWNER)
                && !room.hasModerationRights(this.client.getUser())) {
            this.client.sendResponse(new CanCreateEventComposer(CanCreateEventComposer.ERROR_NOT_THE_OWNER));
            return;
        }

        RoomPromotion roomPromotion = room.getPromotion();

        if (roomPromotion == null) {
            if (room == this.currentRoom()) this.client.sendResponse(new RoomEventCancelComposer());
            return;
        }

        String promotionName = RoomEventText.kept(sentName, roomPromotion.getTitle(), RoomEventText.name(sentName));
        String promotionDescription = RoomEventText.kept(
                sentDescription, roomPromotion.getDescription(), RoomEventText.description(sentDescription));

        if (promotionName.isBlank()) promotionName = roomPromotion.getTitle();

        // Shown hotel-wide, so filtered like the purchase.
        String filteredName = environment().getWordFilter().filter(promotionName, this.client.getUser());
        String filteredDescription = environment().getWordFilter().filter(promotionDescription, this.client.getUser());
        for (RoomAdErrorComposer notice :
                RoomEventText.notices(promotionName, filteredName, promotionDescription, filteredDescription)) {
            this.client.sendResponse(notice);
        }

        roomPromotion.setTitle(filteredName);
        roomPromotion.setDescription(filteredDescription);

        roomPromotion.needsUpdate = true;
        roomPromotion.save();

        room.sendComposer(new RoomPromotionMessageComposer(room, roomPromotion).compose());
    }

    private static GameEnvironment environment() {
        return Emulator.getGameEnvironment();
    }
}
