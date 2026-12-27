package polaris.hotel.items.interactions.wired.triggers;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredTriggerType;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.messages.ServerMessage;

/**
 * Transaction Completed trigger (furni classname {@code wf_trg_transaction_complete}). Fires when a
 * transaction of the room raises a {@link WiredEvent.Type#TRANSACTION_COMPLETE} event: a contract that settled or was
 * paid out, or a give-from-chest box. The picks narrow it to those contracts or boxes ({@link WiredTransactionPicks}).
 */
public class WiredTriggerTransactionComplete extends InteractionWiredTrigger {
    public static final WiredTriggerType type = WiredTriggerType.TRANSACTION_COMPLETE;

    private volatile List<Integer> picks = List.of();
    /** The contracts are always the picks; read by the definition writer as the official furni source. */
    @SuppressWarnings("unused")
    private final int furniSource = WiredSourceUtil.SOURCE_SELECTED;

    public WiredTriggerTransactionComplete(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerTransactionComplete(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        return WiredTransactionPicks.match(this.picks, event);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public WiredTriggerType getType() {
        return type;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        WiredTransactionPicks.write(message, this.picks, room);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(type.code);
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        this.picks = WiredTransactionPicks.read(settings);
        return true;
    }

    @Override
    public String getWiredData() {
        return WiredTransactionPicks.toData(this.picks);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.picks = WiredTransactionPicks.fromData(set.getString("wired_data"));
    }

    @Override
    public void onPickUp() {
        this.picks = List.of();
    }

    @Override
    public boolean isTriggeredByRoomUnit() {
        return false;
    }
}
