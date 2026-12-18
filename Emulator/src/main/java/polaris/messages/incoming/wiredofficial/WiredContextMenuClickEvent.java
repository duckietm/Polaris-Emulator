package polaris.messages.incoming.wiredofficial;

import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.messages.incoming.MessageHandler;

/**
 * Official AIR click on a wired context menu row (1390): {@code bool isUnit, int target, int itemId}. The target is
 * the unit's room index, or the furni id (positive floor, negative wall); the item id is the row's add-on. The server
 * checks the row again (in the room, visible and enabled for this viewer and target) before it raises the click
 * context menu triggers; anything else is ignored.
 */
public class WiredContextMenuClickEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 100;
    }

    @Override
    public void handle() throws Exception {
        boolean isUnit = this.packet.readBoolean();
        int target = this.packet.readInt();
        int itemId = this.packet.readInt();
        WiredContextMenus.click(this.currentRoom(), this.client.getUser(), isUnit, target, itemId);
    }
}
