package polaris.messages.outgoing.wiredofficial;

import java.util.List;
import polaris.hotel.wiredofficial.WiredContextMenuRow;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Official AIR wired context menu of a furni (3571), the answer to a furni click when the room has furni menus:
 * {@code int furniId} (positive floor, negative wall, as the client sent it), then the rows {@code int n, n x (int
 * id, string text, bool enabled)}.
 */
public class WiredFurniContextMenuComposer extends MessageComposer {
    private final int furniId;
    private final List<WiredContextMenuRow> rows;

    public WiredFurniContextMenuComposer(int furniId, List<WiredContextMenuRow> rows) {
        this.furniId = furniId;
        this.rows = rows == null ? List.of() : List.copyOf(rows);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredFurniContextMenuComposer);
        this.response.appendInt(this.furniId);
        this.response.appendInt(this.rows.size());
        for (WiredContextMenuRow row : this.rows) {
            this.response.appendInt(row.id());
            this.response.appendString(row.text());
            this.response.appendBoolean(row.enabled());
        }
        return this.response;
    }
}
