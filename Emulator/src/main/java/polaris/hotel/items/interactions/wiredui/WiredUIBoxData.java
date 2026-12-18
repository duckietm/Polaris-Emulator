package polaris.hotel.items.interactions.wiredui;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;

/**
 * What the six Wired UI boxes keep in their {@code wired_data}: the picked windows, the user source, the box's one
 * option (match group / close existing / close group), the condition quantifier, the action delay and the trigger's
 * input identifiers. Reading never throws: anything unreadable is a box nobody configured.
 */
final class WiredUIBoxData {
    private static final Gson GSON = new Gson();

    List<Integer> itemIds = new ArrayList<>();
    int userSource;
    int option;
    int quantifier;
    int delay;
    List<String> inputs = new ArrayList<>();

    static WiredUIBoxData parse(String json) {
        WiredUIBoxData empty = new WiredUIBoxData();
        if (json == null || !json.trim().startsWith("{")) return empty;
        WiredUIBoxData data;
        try {
            data = GSON.fromJson(json, WiredUIBoxData.class);
        } catch (JsonParseException | IllegalStateException | NumberFormatException _) {
            return empty;
        }
        if (data == null) return empty;
        if (data.itemIds == null) data.itemIds = new ArrayList<>();
        data.itemIds.removeIf(id -> id == null);
        if (data.inputs == null) data.inputs = new ArrayList<>();
        data.inputs.removeIf(input -> input == null);
        return data;
    }

    String toJson() {
        return GSON.toJson(this);
    }

    /** The picks of a save, once each, in pick order. */
    static Set<Integer> picks(int[] furniIds) {
        Set<Integer> picks = new LinkedHashSet<>();
        if (furniIds != null) for (int id : furniIds) picks.add(id);
        return picks;
    }

    /** Writes the picks that still stand in the room, as the editor shows them. */
    static void writePicks(ServerMessage message, Collection<Integer> picks, Room room, int limit) {
        List<Integer> present = new ArrayList<>();
        for (Integer id : picks) {
            UserItem item = room != null ? room.getUserItem(id) : null;
            if (room == null || item != null) present.add(id);
        }
        message.appendInt(limit);
        message.appendInt(present.size());
        for (int id : present) message.appendInt(id);
    }

    /** {@code 1} for a set option, {@code 0} otherwise. */
    static int flag(int[] intParams) {
        return intParams != null && intParams.length > 0 && intParams[0] != 0 ? 1 : 0;
    }
}
