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
import polaris.hotel.wiredofficial.WiredGroupMembership;
import polaris.messages.ServerMessage;

/**
 * wf_trg_group_membership (AIR trigger 31): a user in the room joined (int param 0 = 0) or left (1) a group: the one
 * in the string param, or the room's group when it is empty. The triggering user is that user.
 */
public class WiredTriggerGroupMembership extends InteractionWiredTrigger {
    public static final int CODE = 31;

    private volatile WiredOfficialBoxState state;

    public WiredTriggerGroupMembership(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerGroupMembership(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = new WiredOfficialBoxState(new int[] {0}, new int[0], new int[0]);
                    this.state = current;
                }
            }
        }
        return current;
    }

    /** The group the box listens to: the string's id, else the room's group (0 when it has none). */
    int groupId(Room room) {
        String text = this.state().text().trim();
        if (text.isEmpty()) return room != null ? room.getGuildId() : 0;
        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    @Override
    public WiredTriggerType getType() {
        return WiredTriggerType.CUSTOM;
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        if (event == null) return false;
        int change = this.state().intParam(0) == 1 ? 1 : 0;
        return WiredGroupMembership.matches(event, this.groupId(event.getRoom()), change);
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
        String text = settings.getStringParam() == null
                ? ""
                : settings.getStringParam().trim();
        // "" is the room's group; anything else must be a group id.
        if (!text.isEmpty()) {
            int guildId;
            try {
                guildId = Integer.parseInt(text);
            } catch (NumberFormatException _) {
                guildId = 0;
            }
            text = guildId > 0 ? Integer.toString(guildId) : "";
        }
        settings.setStringParam(text);
        int[] params = settings.getIntParams();
        settings.setIntParams(new int[] {params != null && params.length > 0 && params[0] == 1 ? 1 : 0});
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
