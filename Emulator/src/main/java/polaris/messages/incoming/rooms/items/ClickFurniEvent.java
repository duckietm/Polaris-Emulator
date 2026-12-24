package polaris.messages.incoming.rooms.items;

import java.util.List;
import polaris.Emulator;
import polaris.hotel.items.interactions.InteractionPlant;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wiredofficial.WiredContextMenuRow;
import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wiredofficial.WiredFurniContextMenuComposer;

public class ClickFurniEvent extends MessageHandler {
    private static final String CLICK_TILE_INTERACTION = "room_invisible_click_tile";

    @Override
    public void handle() throws Exception {
        Room room = this.client.getUser().getUserInfo().getCurrentRoom();

        if (room == null) {
            return;
        }

        int itemId = BuildersClubItemIds.fromWire(this.currentRoom(), this.packet.readInt());
        this.packet.readInt();

        if (itemId < 0) {
            UserItem wallItem = WiredContextMenus.furniByWireId(room, itemId);
            if (wallItem == null) return;
            WiredManager.queueUserClicksFurni(room, this.client.getUser().getRoomUnit(), wallItem);
            this.answerContextMenu(room, wallItem);
            return;
        }

        if (!RoomItemInputGuard.isPositiveId(itemId)) {
            return;
        }

        UserItem item = room.getUserItem(itemId);

        if (item == null) {
            return;
        }

        WiredManager.queueUserClicksFurni(room, this.client.getUser().getRoomUnit(), item);

        // AIR 13 treasure hunt: the official client has no "find" packet - a find is a
        // click on one of the items the hunt hid, which answers TreasureHuntUpdate / Fail.
        if (Emulator.getConfig().getBoolean("hotel.treasurehunt.enabled", true)) {
            Emulator.getGameEnvironment().getTreasureHuntManager().onItemClicked(this.client.getUser(), itemId);
        }

        if (isClickTileItem(item)) {
            WiredManager.triggerUserClicksTile(room, this.client.getUser().getRoomUnit(), item);
        }

        if (item instanceof InteractionPlant) {
            item.onClick(this.client, room, new Object[] {0});
        }

        this.answerContextMenu(room, item);
    }

    /** The furni's wired context menu (3571), only when the room has furni menu rows the player sees for it. */
    private void answerContextMenu(Room room, UserItem item) {
        List<WiredContextMenuRow> rows = WiredContextMenus.furniClickRows(room, this.client.getUser(), item);
        if (rows != null) {
            this.client.sendResponse(new WiredFurniContextMenuComposer(WiredContextMenus.wireIdOf(item), rows));
        }
    }

    private boolean isClickTileItem(UserItem item) {
        if (item == null || item.getBaseItem() == null || item.getBaseItem().getInteractionType() == null) {
            return false;
        }

        String interaction = item.getBaseItem().getInteractionType().getName();
        return interaction != null && interaction.equalsIgnoreCase(CLICK_TILE_INTERACTION);
    }
}
