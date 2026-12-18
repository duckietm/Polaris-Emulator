package polaris.hotel.items.interactions.wiredofficial;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.items.FurnitureType;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.messages.ServerMessage;

/**
 * What the official boxes of this package keep: the picks of each furni selection, the int params, the string, the
 * furni and user source of each selection, up to two variable ids and the condition quantifier. Kept in {@code wired_data} as
 * JSON; reading never throws, anything unreadable is a box nobody configured.
 */
final class WiredOfficialBoxState {
    private static final Gson GSON = new Gson();
    /** The official source of a second selection's picks ({@code stuffIds2}); the first selection's is 100. */
    static final int SOURCE_SECOND_PICKS = 101;

    private final int[] defaultInts;
    private final int[] defaultFurniSources;
    private final int[] defaultUserSources;

    private volatile List<Integer> picks = List.of();
    private volatile List<Integer> picks2 = List.of();
    private volatile int[] ints;
    private volatile String text = "";
    private volatile int[] furniSources;
    private volatile int[] userSources;
    private volatile String variableId = "";
    private volatile String variableId2 = "";
    private volatile int quantifier;

    WiredOfficialBoxState(int[] defaultInts, int[] defaultFurniSources, int[] defaultUserSources) {
        this.defaultInts = defaultInts.clone();
        this.defaultFurniSources = defaultFurniSources.clone();
        this.defaultUserSources = defaultUserSources.clone();
        this.reset();
    }

    void reset() {
        this.picks = List.of();
        this.picks2 = List.of();
        this.ints = this.defaultInts.clone();
        this.text = "";
        this.furniSources = this.defaultFurniSources.clone();
        this.userSources = this.defaultUserSources.clone();
        this.variableId = "";
        this.variableId2 = "";
        this.quantifier = 0;
    }

    /** Takes the settings of a save that passed the box's checks. */
    void save(WiredSettings settings, Room room) {
        this.picks = present(room, settings.getFurniIds());
        this.picks2 = this.defaultFurniSources.length > 1 ? present(room, settings.getFurniIds2()) : List.of();
        this.ints = sized(settings.getIntParams(), this.defaultInts);
        String sent = settings.getStringParam();
        this.text = sent == null ? "" : sent;
        this.furniSources = sized(settings.getFurniSourceTypes(), this.defaultFurniSources);
        this.userSources = sized(settings.getUserSourceTypes(), this.defaultUserSources);
        for (int i = 0; i < this.userSources.length; i++) {
            if (!WiredSourceUtil.isSelectableUserSource(this.userSources[i])) {
                this.userSources[i] = this.defaultUserSources[i];
            }
        }
        String[] variables = settings.getVariableIds();
        this.variableId = WiredVariableIds.present(variables) ? variables[0] : "";
        this.variableId2 =
                WiredVariableIds.present(variables) && variables.length > 1 && variables[1] != null ? variables[1] : "";
        this.quantifier = settings.getQuantifierCode() == 1 ? 1 : 0;
    }

    String toJson(int delay) {
        Data data = new Data();
        data.itemIds = new ArrayList<>(this.picks);
        data.itemIds2 = new ArrayList<>(this.picks2);
        data.intParams = this.ints.clone();
        data.text = this.text;
        data.furniSources = this.furniSources.clone();
        data.userSources = this.userSources.clone();
        data.variableId = this.variableId;
        // Left out when empty, so the boxes with one variable keep their stored form.
        data.variableId2 = this.variableId2.isEmpty() ? null : this.variableId2;
        data.quantifier = this.quantifier;
        data.delay = delay;
        return GSON.toJson(data);
    }

    /** Reads stored data; returns the stored delay (0 when none). */
    int load(String json) {
        this.reset();
        if (json == null || !json.trim().startsWith("{")) return 0;
        Data data;
        try {
            data = GSON.fromJson(json, Data.class);
        } catch (JsonParseException | IllegalStateException | NumberFormatException _) {
            return 0;
        }
        if (data == null) return 0;
        this.picks = ids(data.itemIds);
        this.picks2 = ids(data.itemIds2);
        this.ints = sized(data.intParams, this.defaultInts);
        this.text = data.text == null ? "" : data.text;
        this.furniSources = sized(data.furniSources, this.defaultFurniSources);
        this.userSources = sized(data.userSources, this.defaultUserSources);
        this.variableId = data.variableId == null ? "" : data.variableId;
        this.variableId2 = data.variableId2 == null ? "" : data.variableId2;
        this.quantifier = data.quantifier == 1 ? 1 : 0;
        return Math.max(0, data.delay);
    }

    /**
     * The legacy head every box writes: {@code bool false, int limit, int[] picks (those still in the room), int
     * spriteId, int id, String text, int[] intParams, int 0, int code}.
     */
    void writeLegacyHead(ServerMessage message, UserItem box, Room room, int limit, int code) {
        message.appendBoolean(false);
        message.appendInt(limit);
        List<Integer> standing = new ArrayList<>();
        for (Integer id : this.picks) {
            if (room == null || room.getUserItem(id) != null) standing.add(id);
        }
        message.appendInt(standing.size());
        for (int id : standing) message.appendInt(id);
        message.appendInt(box.getBaseItem().getSpriteId());
        message.appendInt(box.getId());
        message.appendString(this.text);
        message.appendInt(this.ints.length);
        for (int value : this.ints) message.appendInt(value);
        message.appendInt(0);
        message.appendInt(code);
    }

    int intParam(int index) {
        int[] values = this.ints;
        return index >= 0 && index < values.length ? values[index] : 0;
    }

    String text() {
        return this.text;
    }

    int furniSource(int slot) {
        int[] values = this.furniSources;
        return slot >= 0 && slot < values.length ? values[slot] : WiredSourceUtil.SOURCE_TRIGGER;
    }

    int userSource(int slot) {
        int[] values = this.userSources;
        return slot >= 0 && slot < values.length ? values[slot] : WiredSourceUtil.SOURCE_TRIGGER;
    }

    int[] furniSources() {
        return this.furniSources.clone();
    }

    int[] userSources() {
        return this.userSources.clone();
    }

    List<Integer> picks() {
        return this.picks;
    }

    int[] picks2() {
        return this.picks2.stream().mapToInt(Integer::intValue).toArray();
    }

    String variableId() {
        return this.variableId;
    }

    /** The second variable id (the boxes with two variables); empty for none. */
    String variableId2() {
        return this.variableId2;
    }

    int quantifier() {
        return this.quantifier;
    }

    /** The picked floor and wall furni of a selection that still stand in the room. */
    List<UserItem> pickedItems(Room room, int slot) {
        List<UserItem> items = new ArrayList<>();
        if (room == null) return items;
        for (Integer id : slot == 0 ? this.picks : this.picks2) {
            UserItem item = room.getUserItem(id);
            if (item != null) items.add(item);
        }
        return items;
    }

    /**
     * The furni of a selection this run: its picks for the picks source (100 for the first selection; 100 or 101 for
     * the second), else the source's own furni.
     */
    List<UserItem> items(WiredContext ctx, int slot) {
        Room room = ctx.room();
        int source = this.furniSource(slot);
        if (slot > 0 && source == SOURCE_SECOND_PICKS) source = WiredSourceUtil.SOURCE_SELECTED;
        List<UserItem> resolved = WiredSourceUtil.resolveItems(ctx, source, this.pickedItems(room, slot));
        List<UserItem> items = new ArrayList<>();
        for (UserItem item : resolved) {
            if (item != null && room != null && room.getUserItem(item.getId()) != null && !items.contains(item)) {
                items.add(item);
            }
        }
        return items;
    }

    /** The floor furni of a selection this run. */
    List<UserItem> floorItems(WiredContext ctx, int slot) {
        List<UserItem> items = this.items(ctx, slot);
        items.removeIf(item -> item.getBaseItem() != null && item.getBaseItem().getType() == FurnitureType.WALL);
        return items;
    }

    /** The units of a user selection this run, once each. */
    List<RoomUnit> users(WiredContext ctx, int slot) {
        List<RoomUnit> units = new ArrayList<>();
        for (RoomUnit unit : WiredSourceUtil.resolveUsers(ctx, this.userSource(slot))) {
            if (unit != null && !units.contains(unit)) units.add(unit);
        }
        return units;
    }

    /** Whether a selection's source is its picks. */
    boolean picksSource(int slot) {
        int source = this.furniSource(slot);
        return source == WiredSourceUtil.SOURCE_SELECTED || (slot > 0 && source == SOURCE_SECOND_PICKS);
    }

    /** The picks a save sends for a selection, as items that stand in the room. */
    static List<UserItem> sentItems(Room room, int[] ids) {
        List<UserItem> items = new ArrayList<>();
        if (room == null || ids == null) return items;
        for (int id : ids) {
            UserItem item = room.getUserItem(id);
            if (item != null && !items.contains(item)) items.add(item);
        }
        return items;
    }

    /** Whether a save's source for a selection is its picks. */
    static boolean sentPicksSource(WiredSettings settings, int slot) {
        int source = settings.furniSource(slot, WiredSourceUtil.SOURCE_TRIGGER);
        return source == WiredSourceUtil.SOURCE_SELECTED || (slot > 0 && source == SOURCE_SECOND_PICKS);
    }

    /** A save's int param, 0 when it sent fewer. */
    static int sentInt(WiredSettings settings, int index) {
        int[] values = settings.getIntParams();
        return values != null && index >= 0 && index < values.length ? values[index] : 0;
    }

    private static List<Integer> present(Room room, int[] ids) {
        Set<Integer> kept = new LinkedHashSet<>();
        if (ids != null) {
            for (int id : ids) {
                if (room == null || room.getUserItem(id) != null) kept.add(id);
            }
        }
        return List.copyOf(kept);
    }

    private static List<Integer> ids(Collection<Integer> stored) {
        Set<Integer> kept = new LinkedHashSet<>();
        if (stored != null) {
            for (Integer id : stored) if (id != null) kept.add(id);
        }
        return List.copyOf(kept);
    }

    /** {@code values} cut or padded to the length of {@code defaults}, padding from {@code defaults}. */
    static int[] sized(int[] values, int[] defaults) {
        int[] sized = Arrays.copyOf(defaults, defaults.length);
        if (values != null) System.arraycopy(values, 0, sized, 0, Math.min(values.length, sized.length));
        return sized;
    }

    private static final class Data {
        List<Integer> itemIds;
        List<Integer> itemIds2;
        int[] intParams;
        String text;
        int[] furniSources;
        int[] userSources;
        String variableId;
        String variableId2;
        int quantifier;
        int delay;
    }
}
