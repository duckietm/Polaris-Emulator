package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredTriggerType;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wiredofficial.WiredContextMenuItemData;
import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.messages.ServerMessage;

/**
 * wf_trg_click_context_menu (AIR trigger 35): a user clicked the wired context menu button in the string param, of the
 * menu type in int param 0 (0 furni, 1 user). The clicker is the triggering user, a clicked unit the clicked user
 * (source 11) and a clicked furni the triggering furni. The editor lists the room's buttons in context entry 11; a save
 * names one of them for that menu type ({@link #INVALID_ITEM}) or none.
 */
public class WiredTriggerClickContextMenu extends InteractionWiredTrigger {
    public static final int CODE = 35;
    public static final String INVALID_ITEM = "wiredfurni.error.context_menu.invalid_item";

    private volatile WiredOfficialBoxState state;

    public WiredTriggerClickContextMenu(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerClickContextMenu(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = new WiredOfficialBoxState(
                            new int[] {WiredContextMenuItemData.MENU_USER}, new int[0], new int[0]);
                    this.state = current;
                }
            }
        }
        return current;
    }

    /** The menu type the trigger listens to (0 furni, 1 user). */
    public int getMenuType() {
        return this.state().intParam(0) == WiredContextMenuItemData.MENU_FURNI
                ? WiredContextMenuItemData.MENU_FURNI
                : WiredContextMenuItemData.MENU_USER;
    }

    /** The button id the trigger listens to; empty when unconfigured. */
    public String getButtonId() {
        return this.state().text();
    }

    @Override
    public WiredTriggerType getType() {
        return WiredTriggerType.CUSTOM;
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        if (event == null || event.getType() != WiredEvent.Type.CUSTOM) return false;
        String buttonId = this.getButtonId();
        if (buttonId.isEmpty()) return false;
        String expected = WiredContextMenus.eventText(this.getMenuType(), buttonId);
        return event.getText().map(expected::equals).orElse(false);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean isTriggeredByRoomUnit() {
        return true;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        this.state().writeLegacyHead(message, this, room, WiredManager.MAXIMUM_FURNI_SELECTION, CODE);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        return this.saveData(settings, null);
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) {
        int[] params = settings.getIntParams();
        int menuType = params != null && params.length > 0 && params[0] == WiredContextMenuItemData.MENU_FURNI
                ? WiredContextMenuItemData.MENU_FURNI
                : WiredContextMenuItemData.MENU_USER;
        String buttonId = settings.getStringParam() == null
                ? ""
                : settings.getStringParam().trim();
        if (!buttonId.isEmpty() && !WiredContextMenus.hasButton(settings.getRoom(), menuType, buttonId)) {
            throw new WiredSaveRefusedException(INVALID_ITEM);
        }
        settings.setStringParam(buttonId);
        settings.setIntParams(new int[] {menuType});
        settings.setFurniIds(new int[0]);
        this.state().save(settings, settings.getRoom());
        return true;
    }

    @Override
    public String getWiredData() {
        return this.state().toJson(0);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.state().load(set.getString("wired_data"));
    }

    @Override
    public void onPickUp() {
        this.state().reset();
    }
}
