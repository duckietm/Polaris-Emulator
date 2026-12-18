package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.wired.WiredConditionType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredQuantifier;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredOfficialQuantifier;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.ServerMessage;

/**
 * wf_cnd_ui_is_open (AIR condition 47): the users have the window of a picked Wired UI furni open; with the option,
 * any window of the same (non-empty) window group counts too. All or any of the users, by the quantifier; no users
 * (bots and players without a client are no users here) is false.
 */
public class WiredConditionUIIsOpen extends InteractionWiredCondition implements WiredOfficialQuantifier {
    public static final int CODE = 47;

    static final int QUANTIFIER_ALL = 0;
    static final int QUANTIFIER_ANY = 1;

    private volatile List<Integer> picks = List.of();
    private int userSource = WiredSourceUtil.SOURCE_TRIGGER;
    private int matchGroup;
    private int quantifier = QUANTIFIER_ALL;
    /** The windows are always the picks; read by the definition writer as the official furni source. */
    @SuppressWarnings("unused")
    private final int furniSource = WiredSourceUtil.SOURCE_SELECTED;

    public WiredConditionUIIsOpen(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionUIIsOpen(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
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

    @Override
    public WiredConditionType getType() {
        return WiredConditionType.USER_ATTRIBUTE;
    }

    /**
     * Only players with a client can have a window, so bots, pets and players without one are left out; with no
     * such player left the condition is false, for the "not" twin too.
     */
    @Override
    public boolean evaluate(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return false;
        List<User> players = new ArrayList<>();
        for (RoomUnit unit : WiredSourceUtil.resolveUsers(ctx, this.userSource)) {
            User user = unit == null ? null : room.getUser(unit);
            if (user != null && user.getClient() != null && !players.contains(user)) players.add(user);
        }
        if (players.isEmpty()) return false;

        List<InteractionWiredUI> windows = WiredUISupport.pickedWindows(room, this.picks);
        boolean matchGroup = this.matchGroup != 0;
        List<Boolean> results = new ArrayList<>();
        for (User user : players) {
            results.add(WiredUISupport.isOpen(room, user, windows, matchGroup));
        }
        boolean result = WiredQuantifier.fold(results, this.quantifier != QUANTIFIER_ANY);
        return this.negated() != result;
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        WiredUIBoxData.writePicks(message, this.picks, room, WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        message.appendInt(1);
        message.appendInt(this.matchGroup);
        message.appendInt(0);
        message.appendInt(this.code());
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        String refusal = WiredUISupport.pickRefusal(settings.getRoom(), settings.getFurniIds());
        if (refusal != null) throw new WiredSaveRefusedException(refusal);
        this.picks = List.copyOf(WiredUIBoxData.picks(settings.getFurniIds()));
        this.matchGroup = WiredUIBoxData.flag(settings.getIntParams());
        this.userSource = normalizeUserSource(settings.userSource(0, WiredSourceUtil.SOURCE_TRIGGER));
        this.quantifier = normalizeQuantifier(settings.getQuantifierCode());
        return true;
    }

    @Override
    public String getWiredData() {
        WiredUIBoxData data = new WiredUIBoxData();
        data.itemIds = new ArrayList<>(this.picks);
        data.userSource = this.userSource;
        data.option = this.matchGroup;
        data.quantifier = this.quantifier;
        return data.toJson();
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        WiredUIBoxData data = WiredUIBoxData.parse(set.getString("wired_data"));
        this.picks = List.copyOf(new LinkedHashSet<>(data.itemIds));
        this.userSource = normalizeUserSource(data.userSource);
        this.matchGroup = data.option != 0 ? 1 : 0;
        this.quantifier = normalizeQuantifier(data.quantifier);
    }

    @Override
    public void onPickUp() {
        this.picks = List.of();
        this.userSource = WiredSourceUtil.SOURCE_TRIGGER;
        this.matchGroup = 0;
        this.quantifier = QUANTIFIER_ALL;
    }

    @Override
    public int officialQuantifierCode() {
        return this.quantifier;
    }

    /** The picked windows, by furni id. */
    public List<Integer> getPicks() {
        return this.picks;
    }

    private static int normalizeQuantifier(int value) {
        return value == QUANTIFIER_ANY ? QUANTIFIER_ANY : QUANTIFIER_ALL;
    }

    private static int normalizeUserSource(int value) {
        return WiredSourceUtil.isDefaultUserSource(value) ? value : WiredSourceUtil.SOURCE_TRIGGER;
    }
}
