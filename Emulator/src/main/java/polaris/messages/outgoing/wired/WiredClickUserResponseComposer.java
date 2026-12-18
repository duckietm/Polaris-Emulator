package polaris.messages.outgoing.wired;

import java.util.List;
import polaris.hotel.wiredofficial.WiredContextMenuRow;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * Official AIR 13 {@code WiredClickUserResponse}: after the client reported the clicked unit the server answers with
 * the same room index, whether the normal menu may still open and the unit's wired context menu rows ({@code int n, n
 * x (int id, string text, bool enabled)}; none without context menu items). With rows the client shows the WIRED
 * menu instead of the normal one.
 */
public class WiredClickUserResponseComposer extends MessageComposer {
    private final int index;
    private final boolean openMenu;
    private final List<WiredContextMenuRow> rows;

    public WiredClickUserResponseComposer(int index, boolean openMenu) {
        this(index, openMenu, List.of());
    }

    public WiredClickUserResponseComposer(int index, boolean openMenu, List<WiredContextMenuRow> rows) {
        this.index = index;
        this.openMenu = openMenu;
        this.rows = rows == null ? List.of() : List.copyOf(rows);
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.WiredClickUserResponseComposer);
        this.response.appendInt(this.index);
        this.response.appendBoolean(this.openMenu);
        this.response.appendInt(this.rows.size());
        for (WiredContextMenuRow row : this.rows) {
            this.response.appendInt(row.id());
            this.response.appendString(row.text());
            this.response.appendBoolean(row.enabled());
        }
        return this.response;
    }
}
