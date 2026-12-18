package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredEffect;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredInputGuard;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

/**
 * The two window actions: picked Wired UI furni, a user source, one option and the action delay. The legacy code
 * each writes is its own (159 / 160, free in the legacy action space); the definition writer turns it into the
 * official 67 / 68.
 */
abstract class WiredEffectUIBase extends InteractionWiredEffect {
    private volatile List<Integer> picks = List.of();
    private int userSource = WiredSourceUtil.SOURCE_TRIGGER;
    private int option;
    /** The windows are always the picks; read by the definition writer as the official furni source. */
    @SuppressWarnings("unused")
    private final int furniSource = WiredSourceUtil.SOURCE_SELECTED;

    WiredEffectUIBase(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    WiredEffectUIBase(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** The legacy action code the box writes. */
    abstract int legacyCode();

    /** Does the action to the users' windows of the picked furni. */
    abstract void apply(Room room, List<User> users, List<InteractionWiredUI> windows, boolean option);

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.SHOW_MESSAGE;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        List<InteractionWiredUI> windows = WiredUISupport.pickedWindows(room, this.picks);
        if (windows.isEmpty()) return;
        List<User> users = new ArrayList<>();
        for (RoomUnit unit : WiredSourceUtil.resolveUsers(ctx, this.userSource)) {
            User user = room.getUser(unit);
            if (user != null && !users.contains(user)) users.add(user);
        }
        if (!users.isEmpty()) this.apply(room, users, windows, this.option != 0);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean requiresTriggeringUser() {
        return this.userSource == WiredSourceUtil.SOURCE_TRIGGER;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        WiredUIBoxData.writePicks(message, this.picks, room, WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        message.appendInt(1);
        message.appendInt(this.option);
        message.appendInt(0);
        message.appendInt(this.legacyCode());
        message.appendInt(this.getDelay());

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
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        String refusal = WiredUISupport.pickRefusal(settings.getRoom(), settings.getFurniIds());
        if (refusal != null) throw new WiredSaveRefusedException(refusal);
        int delay = settings.getDelay();
        if (delay < 0 || delay > WiredInputGuard.maxDelay()) throw new WiredSaveException("Delay too long");

        this.picks = List.copyOf(WiredUIBoxData.picks(settings.getFurniIds()));
        this.option = WiredUIBoxData.flag(settings.getIntParams());
        this.userSource = normalizeUserSource(settings.userSource(0, WiredSourceUtil.SOURCE_TRIGGER));
        this.setDelay(delay);
        return true;
    }

    @Override
    public String getWiredData() {
        WiredUIBoxData data = new WiredUIBoxData();
        data.itemIds = new ArrayList<>(this.picks);
        data.userSource = this.userSource;
        data.option = this.option;
        data.delay = this.getDelay();
        return data.toJson();
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        WiredUIBoxData data = WiredUIBoxData.parse(set.getString("wired_data"));
        this.picks = List.copyOf(new LinkedHashSet<>(data.itemIds));
        this.userSource = normalizeUserSource(data.userSource);
        this.option = data.option != 0 ? 1 : 0;
        this.setDelay(Math.max(0, data.delay));
    }

    @Override
    public void onPickUp() {
        this.picks = List.of();
        this.userSource = WiredSourceUtil.SOURCE_TRIGGER;
        this.option = 0;
        this.setDelay(0);
    }

    /** The picked windows, by furni id. */
    public List<Integer> getPicks() {
        return this.picks;
    }

    private static int normalizeUserSource(int value) {
        return WiredSourceUtil.isDefaultUserSource(value) ? value : WiredSourceUtil.SOURCE_TRIGGER;
    }
}
