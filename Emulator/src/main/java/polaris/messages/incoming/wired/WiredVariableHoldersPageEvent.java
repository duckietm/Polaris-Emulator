package polaris.messages.incoming.wired;

import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.variables.RoomWiredVariableCatalog;
import polaris.messages.incoming.MessageHandler;
import polaris.messages.outgoing.wired.WiredVariableHoldersPageComposer;

/**
 * Official AIR 13 variable overview page (975): one page of the holders of a wired variable with the
 * user-type and sort filters, answered by {@code WiredUserVariablesPage}.
 */
public class WiredVariableHoldersPageEvent extends MessageHandler {
    private static final int MAX_PAGE_SIZE = 200;

    @Override
    public void handle() throws Exception {
        String variableId = this.packet.readString();
        int page = this.packet.readInt();
        int pageSize = this.packet.readInt();
        // The client sends the sort before the user type; the answer carries them the other way round.
        int sortTypeFilter = this.packet.readInt();
        int userTypeFilter = this.packet.readInt();
        Room room = currentRoom();

        if (room == null || !room.canInspectWired(this.client.getUser())) {
            return;
        }

        int safePageSize = Math.clamp(pageSize, 1, MAX_PAGE_SIZE);
        int safePage = Math.max(1, page);

        int firstIndex = (int) Math.min((long) (safePage - 1) * safePageSize, Integer.MAX_VALUE - MAX_PAGE_SIZE);
        RoomWiredVariableCatalog.HolderPage holders = RoomWiredVariableCatalog.holderPage(
                room, variableId, userTypeFilter, sortTypeFilter, firstIndex, safePageSize);

        this.client.sendResponse(new WiredVariableHoldersPageComposer(
                variableId,
                holders.total(),
                safePage,
                safePageSize,
                holders.holders(),
                userTypeFilter,
                sortTypeFilter));
    }

    @Override
    public int getRatelimit() {
        return 250;
    }
}
