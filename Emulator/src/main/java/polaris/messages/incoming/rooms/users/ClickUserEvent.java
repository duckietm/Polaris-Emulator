package polaris.messages.incoming.rooms.users;

import polaris.hotel.bots.Bot;
import polaris.hotel.items.interactions.wired.triggers.WiredTriggerUserClicksUser;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wiredofficial.WiredUnitClicks;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.users.InClientLinkComposer;

public class ClickUserEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();

        if (room == null) {
            return;
        }

        RoomUnit clickingUser = this.client.getUser().getRoomUnit();

        if (clickingUser == null) {
            return;
        }

        int roomUnitId = this.packet.readInt();
        RoomUnit clicked = clickedUnit(room, roomUnitId);

        if (clicked == null) {
            return;
        }

        // One click may also come as WiredUserSelected (3122): only the first of the two fires the trigger.
        WiredUnitClicks.Decision decision =
                WiredUnitClicks.click(room, clickingUser, clicked, WiredUnitClicks.Packet.CLICK_USER);

        if (WiredTriggerUserClicksUser.hasPendingIgnoreLook(clickingUser)) {
            this.client.sendResponse(new InClientLinkComposer("avatar-info/block-rotate"));
        }

        if (decision.menuBlocked()) {
            this.client.sendResponse(new InClientLinkComposer("avatar-info/block-menu"));
        }
    }

    static RoomUnit clickedUnit(Room room, int roomUnitId) {
        User clickedUser = room.getUserByRoomUnitId(roomUnitId);
        if (clickedUser != null) {
            return clickedUser.getRoomUnit();
        }

        Bot clickedBot = room.getBotByRoomUnitId(roomUnitId);
        return clickedBot != null ? clickedBot.getRoomUnit() : null;
    }
}
