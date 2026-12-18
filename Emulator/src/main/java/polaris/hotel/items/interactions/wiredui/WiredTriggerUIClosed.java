package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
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
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.ServerMessage;

/**
 * wf_trg_ui_closed (AIR trigger 32): a player ended the window of a picked Wired UI furni themselves (its close,
 * a dialog button or a cutscene option). Closes by wired do not count. The triggering user is that player, the
 * triggering furni the UI furni.
 */
public class WiredTriggerUIClosed extends InteractionWiredTrigger {
    public static final int CODE = 32;

    private volatile List<Integer> picks = List.of();
    /** The windows are always the picks; read by the definition writer as the official furni source. */
    @SuppressWarnings("unused")
    private final int furniSource = WiredSourceUtil.SOURCE_SELECTED;

    public WiredTriggerUIClosed(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerUIClosed(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public WiredTriggerType getType() {
        return WiredTriggerType.CUSTOM;
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        return WiredUISupport.isClosedEvent(event, this.picks);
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
        message.appendBoolean(false);
        WiredUIBoxData.writePicks(message, this.picks, room, WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(CODE);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        return this.saveData(settings, null);
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) {
        String refusal = WiredUISupport.pickRefusal(settings.getRoom(), settings.getFurniIds());
        if (refusal != null) throw new WiredSaveRefusedException(refusal);
        this.picks = List.copyOf(WiredUIBoxData.picks(settings.getFurniIds()));
        return true;
    }

    @Override
    public String getWiredData() {
        WiredUIBoxData data = new WiredUIBoxData();
        data.itemIds = new ArrayList<>(this.picks);
        return data.toJson();
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        WiredUIBoxData data = WiredUIBoxData.parse(set.getString("wired_data"));
        this.picks = List.copyOf(new LinkedHashSet<>(data.itemIds));
    }

    @Override
    public void onPickUp() {
        this.picks = List.of();
    }

    /** The picked windows, by furni id. */
    public List<Integer> getPicks() {
        return this.picks;
    }
}
