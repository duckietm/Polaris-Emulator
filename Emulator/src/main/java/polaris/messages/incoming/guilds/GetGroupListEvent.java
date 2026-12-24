package polaris.messages.incoming.guilds;

import polaris.hotel.guilds.invitations.GroupInvitationManager;
import polaris.hotel.guilds.invitations.GroupListOrder;
import polaris.messages.incoming.MessageHandler;

/**
 * Groups overview list (AIR 2562): {@code int requestId, int listType, int chunkIndex, int chunkSize, string query}, then
 * {@code int sortOrder} from a client that has the order menu; answered with 9501.
 */
public class GetGroupListEvent extends MessageHandler {
    @Override
    public int getRatelimit() {
        return 250;
    }

    @Override
    public void handle() throws Exception {
        int requestId = this.packet.readInt();
        int listType = this.packet.readInt();
        int chunkIndex = this.packet.readInt();
        this.packet.readInt(); // chunkSize: always 100, the answer says 100 whatever was asked
        String query = this.packet.readString();
        int sortOrder = this.packet.bytesAvailable() >= 4 ? this.packet.readInt() : GroupListOrder.UNSORTED;
        GroupInvitationManager invitations = GroupInvitationManager.current();
        if (invitations == null) return;
        invitations.sendGroupList(this.client.getUser(), requestId, listType, chunkIndex, query, sortOrder);
    }
}
