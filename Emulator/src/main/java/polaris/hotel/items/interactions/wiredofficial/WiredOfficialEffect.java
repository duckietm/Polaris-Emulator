package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredInputGuard;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.protocol.WiredOfficialSecondaryPicks;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.hotel.wired.protocol.WiredOfficialVariableIds;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

/**
 * The actions of this package. Each writes its own legacy code (a free seat of the legacy action space, 161-169); the
 * definition writer turns it into the official code. What a box keeps is a {@link WiredOfficialBoxState}.
 */
abstract class WiredOfficialEffect extends InteractionWiredEffect
        implements WiredOfficialSources, WiredOfficialSecondaryPicks, WiredOfficialVariableIds {
    private volatile WiredOfficialBoxState state;

    WiredOfficialEffect(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    WiredOfficialEffect(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The legacy action code the box writes. */
    abstract int legacyCode();

    /** A fresh state with the box's default int params and sources. */
    abstract WiredOfficialBoxState newState();

    /**
     * Checks a save before anything is kept; throws {@link
     * polaris.hotel.items.interactions.wired.WiredSaveRefusedException} with the official key to refuse it.
     */
    abstract void validate(WiredSettings settings, Room room);

    /** Whether the box's delay may be set (the speech visibility action runs at once). */
    boolean allowsDelay() {
        return true;
    }

    final WiredOfficialBoxState state() {
        WiredOfficialBoxState current = this.state;
        if (current == null) {
            synchronized (this) {
                current = this.state;
                if (current == null) {
                    current = this.newState();
                    this.state = current;
                }
            }
        }
        return current;
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        Room room = settings.getRoom() != null ? settings.getRoom() : this.getRoom();
        int delay = this.allowsDelay() ? settings.getDelay() : 0;
        if (delay < 0 || delay > WiredInputGuard.maxDelay()) throw new WiredSaveException("Delay too long");
        this.validate(settings, room);
        this.state().save(settings, room);
        this.setDelay(delay);
        return true;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        this.state().writeLegacyHead(message, this, room, WiredManager.MAXIMUM_FURNI_SELECTION, this.legacyCode());
        message.appendInt(this.allowsDelay() ? this.getDelay() : 0);
        List<Integer> invalidTriggers = new ArrayList<>();
        if (this.requiresTriggeringUser() && room != null && room.getRoomSpecialTypes() != null) {
            for (InteractionWiredTrigger trigger : room.getRoomSpecialTypes().getTriggers(this.getX(), this.getY())) {
                if (!trigger.isTriggeredByRoomUnit())
                    invalidTriggers.add(trigger.getBaseItem().getSpriteId());
            }
        }
        message.appendInt(invalidTriggers.size());
        for (int spriteId : invalidTriggers) message.appendInt(spriteId);
    }

    @Override
    public String getWiredData() {
        return this.state().toJson(this.getDelay());
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        int delay = this.state().load(set.getString("wired_data"));
        this.setDelay(this.allowsDelay() ? delay : 0);
    }

    @Override
    public void onPickUp() {
        this.state().reset();
        this.setDelay(0);
    }

    @Override
    public int[] officialFurniSources() {
        return this.state().furniSources();
    }

    @Override
    public int[] officialUserSources() {
        return this.state().userSources();
    }

    @Override
    public int[] officialFurniIds2() {
        return this.state().picks2();
    }

    @Override
    public String[] officialVariableIds() {
        return WiredVariableIds.list(this.state().variableId(), this.state().variableId2());
    }
}
