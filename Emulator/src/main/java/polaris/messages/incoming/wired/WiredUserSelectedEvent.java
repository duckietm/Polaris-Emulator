package polaris.messages.incoming.wired;

import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.hotel.wiredofficial.WiredUnitClicks;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wired.WiredClickUserResponseComposer;

/**
 * Official AIR 13 {@code HabboUserDefinedRoomEvents.userSelected} (3122).
 *
 * <p>The client only sends this while {@code WiredEnvironment.hasClickUserWired} is set, and then
 * waits for {@code WiredClickUserResponse} before it decides whether to open the avatar menu. Every unit type is
 * answered (users, pets, bots), with the unit's wired context menu rows.
 */
public class WiredUserSelectedEvent extends MessageHandler {
    @Override
    public void handle() throws Exception {
        int roomIndex = this.packet.readInt();
        Room room = currentRoom();

        if (room == null || this.client.getUser() == null) {
            return;
        }

        User viewer = this.client.getUser();
        RoomUnit clickingUser = viewer.getRoomUnit();
        RoomUnit clicked = WiredContextMenus.unitByIndex(room, roomIndex);

        if (clickingUser == null || clicked == null) {
            this.client.sendResponse(new WiredClickUserResponseComposer(roomIndex, true));
            return;
        }

        // The renderer also reports the click as ClickUser (10020): whichever comes first fires the trigger and
        // decides whether the menu is blocked. A pet or bot fires nothing here, as before.
        boolean blocked;
        if (clicked.getRoomUnitType() == RoomUnitType.USER) {
            blocked = WiredUnitClicks.click(room, clickingUser, clicked, WiredUnitClicks.Packet.USER_SELECTED)
                    .menuBlocked();
        } else {
            WiredUnitClicks.Decision reused =
                    WiredUnitClicks.reuse(clickingUser, clicked, WiredUnitClicks.Packet.USER_SELECTED);
            blocked = reused != null && reused.menuBlocked();
        }

        this.client.sendResponse(new WiredClickUserResponseComposer(
                roomIndex, !blocked, WiredContextMenus.unitRows(room, viewer, clicked)));
    }

    @Override
    public int getRatelimit() {
        return 50;
    }
}
