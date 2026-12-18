package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionDefault;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wiredui.WiredUIConfiguration;
import polaris.hotel.wiredui.WiredUIType;
import polaris.messages.outgoing.wiredui.WiredUIOpenConfigurationComposer;

/**
 * A Wired UI furni ({@code wf_ui_notification}, {@code wf_ui_warning}, {@code wf_ui_confirmation},
 * {@code wf_ui_keyboard}, {@code wf_ui_cutscene_options}): it holds one window, which wf_act_open_ui shows to
 * players. Using it opens the window's configuration for a player who may open wired editors in the room. The
 * window is kept in the furni's {@code wired_data} and goes with the furni into the inventory and back.
 */
public class InteractionWiredUI extends InteractionDefault {
    private final WiredUIConfiguration configuration;

    public InteractionWiredUI(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
        this.configuration = WiredUIConfiguration.load(storedWindow(set), windowType(baseItem));
    }

    public InteractionWiredUI(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
        this.configuration = WiredUIConfiguration.load(null, windowType(item));
    }

    /** The window this furni holds. */
    public WiredUIConfiguration configuration() {
        return this.configuration;
    }

    @Override
    public void onClick(GameClient client, Room room, Object[] objects) {
        if (client == null || room == null || client.getUser() == null) return;
        if (room.canInspectWired(client.getUser())) {
            client.sendResponse(new WiredUIOpenConfigurationComposer(this.getId()));
        }
    }

    @Override
    public boolean canWalkOn(RoomUnit roomUnit, Room room, Object[] objects) {
        return false;
    }

    @Override
    public boolean isWalkable() {
        return false;
    }

    @Override
    public boolean allowWiredResetState() {
        return false;
    }

    private static int windowType(Item baseItem) {
        if (baseItem == null || baseItem.getInteractionType() == null) return WiredUIType.NONE;
        return WiredUIType.forInteraction(baseItem.getInteractionType().getName());
    }

    /** The stored window; a row read without the column (or none stored) is a new window. */
    private static String storedWindow(ResultSet set) {
        try {
            return set.getString("wired_data");
        } catch (SQLException | RuntimeException _) {
            return null;
        }
    }
}
