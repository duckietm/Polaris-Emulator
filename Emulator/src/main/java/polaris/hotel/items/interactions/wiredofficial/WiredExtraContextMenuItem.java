package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.hotel.wired.protocol.WiredOfficialVariableIds;
import polaris.hotel.wiredofficial.WiredContextMenuItemData;
import polaris.hotel.wiredofficial.WiredContextMenus;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.wired.WiredEnvironmentComposer;

/**
 * wf_xtra_context_menu_item (AIR add-on 2004): one button of the room's wired context menu, for units (user menu) or
 * furni (furni menu), with its restrictions and its visibility and enable predicates. See
 * {@link WiredContextMenuItemData} for the parameters and {@link WiredContextMenus} for what the room does with them.
 * The button id is room-unique per menu type; an item without one is inactive.
 */
public class WiredExtraContextMenuItem extends InteractionWiredExtra
        implements WiredOfficialVariableIds, WiredOfficialSources {
    /** Legacy and official addon code (AIR AddonCodes.CONTEXT_MENU_ITEM). */
    public static final int CODE = 2004;

    private volatile WiredContextMenuItemData data = WiredContextMenuItemData.empty();

    public WiredExtraContextMenuItem(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredExtraContextMenuItem(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The item's settings. */
    public WiredContextMenuItemData data() {
        WiredContextMenuItemData current = this.data;
        return current != null ? current : WiredContextMenuItemData.empty();
    }

    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) {
        Room room = settings.getRoom();
        WiredContextMenuItemData sent = WiredContextMenuItemData.fromSave(
                settings.getIntParams(),
                filterLabel(settings.getStringParam()),
                settings.getVariableIds(),
                settings.getUserSourceTypes());
        String refusal = WiredContextMenus.saveRefusal(room, this.getId(), sent);
        if (refusal != null) throw new WiredSaveRefusedException(refusal);
        this.data = WiredContextMenuItemData.fromJson(sent.toJson());
        refreshEnvironment(room);
        return true;
    }

    /** The button's text goes through the word filter: everybody in the room reads it. The button id stays as sent. */
    private static String filterLabel(String stringParam) {
        int tab = stringParam == null ? -1 : stringParam.indexOf('\t');
        if (tab < 0 || tab == stringParam.length() - 1) return stringParam;
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        WordFilter filter = environment == null ? null : environment.getWordFilter();
        String filtered = filter == null ? null : filter.filter(stringParam.substring(tab + 1), null);
        return filtered == null ? stringParam : stringParam.substring(0, tab + 1) + filtered;
    }

    @Override
    public String getWiredData() {
        return this.data().toJson();
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        WiredContextMenuItemData current = this.data();
        int[] ints = current.intParams();
        message.appendBoolean(false);
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString(current.isActive() || !current.buttonText().isEmpty() ? current.stringParam() : "");
        message.appendInt(ints.length);
        for (int value : ints) message.appendInt(value);
        message.appendInt(0);
        message.appendInt(CODE);
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.data = WiredContextMenuItemData.fromJson(set.getString("wired_data"));
    }

    @Override
    public void onPickUp() {
        this.data = WiredContextMenuItemData.empty();
    }

    @Override
    public void onPlace(Room room) {
        super.onPlace(room);
        refreshEnvironment(room);
    }

    @Override
    public void onPickUp(Room room) {
        super.onPickUp(room);
        refreshEnvironment(room);
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) throws Exception {}

    @Override
    public boolean hasConfiguration() {
        return true;
    }

    @Override
    public String[] officialVariableIds() {
        return this.data().officialVariableIds();
    }

    @Override
    public int[] officialFurniSources() {
        return new int[WiredContextMenuItemData.VARIABLE_COUNT];
    }

    @Override
    public int[] officialUserSources() {
        return this.data().userSources();
    }

    /** The room's players learn whether it now has user / furni menus. */
    private static void refreshEnvironment(Room room) {
        if (room != null && room.isLoaded() && room.getUserCount() > 0) {
            room.sendComposer(new WiredEnvironmentComposer(room).compose());
        }
    }
}
