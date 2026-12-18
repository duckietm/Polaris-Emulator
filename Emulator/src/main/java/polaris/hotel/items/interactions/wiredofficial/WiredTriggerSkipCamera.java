package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredTriggerType;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.messages.ServerMessage;

/**
 * wf_trg_cine_skip_camera (AIR trigger 34): a user skipped the wired camera control (628, once the server accepted it
 * and gave the camera back). The triggering user is that user. No params.
 */
public class WiredTriggerSkipCamera extends InteractionWiredTrigger {
    public static final int CODE = 34;

    private volatile WiredOfficialBoxState state;

    public WiredTriggerSkipCamera(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerSkipCamera(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = new WiredOfficialBoxState(new int[0], new int[0], new int[0]);
                    this.state = current;
                }
            }
        }
        return current;
    }

    @Override
    public WiredTriggerType getType() {
        return WiredTriggerType.CUSTOM;
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        return WiredCinematic.isSkipEvent(event);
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
        settings.setIntParams(new int[0]);
        settings.setStringParam("");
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
