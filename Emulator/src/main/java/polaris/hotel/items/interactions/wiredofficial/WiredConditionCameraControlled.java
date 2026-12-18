package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.RoomUnitType;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredConditionType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredQuantifier;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredOfficialQuantifier;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.messages.ServerMessage;

/**
 * wf_cnd_cine_camera_controlled (AIR condition 48): WIRED controls the camera of the selected users (all or any, by
 * the quantifier). Pets and bots are skipped; with no users left the box answers false, as its "not" twin does.
 */
public class WiredConditionCameraControlled extends InteractionWiredCondition
        implements WiredOfficialQuantifier, WiredOfficialSources {
    public static final int CODE = 48;

    private volatile WiredOfficialBoxState state;

    public WiredConditionCameraControlled(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionCameraControlled(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The code the editor knows the box by. */
    int code() {
        return CODE;
    }

    /** Whether the box answers the other way round (the "not" twin). */
    boolean negated() {
        return false;
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = new WiredOfficialBoxState(
                            new int[0], new int[0], new int[] {WiredSourceUtil.SOURCE_TRIGGER});
                    this.state = current;
                }
            }
        }
        return current;
    }

    @Override
    public WiredConditionType getType() {
        return this.negated() ? WiredConditionType.NOT_USER_ATTRIBUTE : WiredConditionType.USER_ATTRIBUTE;
    }

    @Override
    public boolean evaluate(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return false;
        List<Boolean> results = new ArrayList<>();
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            if (unit.getRoomUnitType() != RoomUnitType.USER) continue;
            User user = room.getUser(unit);
            if (user != null) results.add(WiredCinematic.isControlled(room, user));
        }
        if (results.isEmpty()) return false;
        return this.negated() != WiredQuantifier.fold(results, this.state().quantifier() != 1);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        this.state().writeLegacyHead(message, this, room, WiredManager.MAXIMUM_FURNI_SELECTION, this.code());
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        settings.setIntParams(new int[0]);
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

    @Override
    public int officialQuantifierCode() {
        return this.state().quantifier();
    }

    @Override
    public int[] officialFurniSources() {
        return this.state().furniSources();
    }

    @Override
    public int[] officialUserSources() {
        return this.state().userSources();
    }
}
