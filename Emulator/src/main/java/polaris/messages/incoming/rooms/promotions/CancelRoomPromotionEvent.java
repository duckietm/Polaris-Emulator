package polaris.messages.incoming.rooms.promotions;

import polaris.hotel.rooms.Room;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.rooms.promotions.RoomEventCancelComposer;

/**
 * CancelEventMessageComposer (2725): the owner, a rights holder or staff ends the room event from the event settings window
 * (AIR navigator/inroom/RoomEventViewCtrl, "end_button"). The promotion id is the room id, as in
 * RoomPromotionMessageComposer. Everyone in the room drops the event banner on RoomEventCancel (3479).
 */
public class CancelRoomPromotionEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 500;
    }

    @Override
    public void handle() throws Exception {
        int promotionId = this.packet.readInt();
        Room room = this.currentRoom();

        if (room == null || !mayCancel(room.getId(), promotionId)) return;

        if (!room.isOwner(this.client.getUser()) && !room.hasModerationRights(this.client.getUser())) return;

        if (!room.getPromotionManager().endPromotion((int) (System.currentTimeMillis() / 1000L))) {
            this.client.sendResponse(new RoomEventCancelComposer());
            return;
        }

        room.sendComposer(new RoomEventCancelComposer().compose());
    }

    /** The event of the room the user stands in, and only that one. */
    static boolean mayCancel(int roomId, int promotionId) {
        return promotionId > 0 && roomId == promotionId;
    }
}
