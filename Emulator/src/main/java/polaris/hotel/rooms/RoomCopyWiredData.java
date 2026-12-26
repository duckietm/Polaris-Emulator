package polaris.hotel.rooms;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Re-points a wired box's saved data at the furni of a copied room. A box names the furni it works on (and the
 * variables, chests and contracts it uses, which are furni too) by item id; a copy's furni have new ids, so the
 * ids in the data are replaced by those of the copies.
 *
 * <p>Only numbers under a field that names a furni are touched (item, furni, chest, contract, variable, picked,
 * selected, secondary, target and audience ids), and only when the number is the id of a furni that was copied:
 * a base item id, a hand item, a colour or a delay stays what it is. A variable is also saved as text, by the id of
 * the furni that defines it ({@code custom:12}, {@code user:12}, or just {@code 12} in a field for variables): that
 * id follows too.
 */
public final class RoomCopyWiredData {
    private static final String[] FURNI_FIELDS = {
        "item", "furni", "chest", "contract", "variable", "picked", "selected", "secondary", "target", "audience"
    };
    private static final String[] OTHER_IDS = {"base", "hand", "sprite", "inventory", "cached", "group", "type_id"};
    private static final Pattern VARIABLE_TOKEN = Pattern.compile("(custom:|user:|furni:|room:|ctx:|)(\\d{1,10})");

    private RoomCopyWiredData() {}

    /** The data with every furni id replaced; the data itself when it is not JSON or names none of the furni. */
    public static String remap(String wiredData, Map<Integer, Integer> newIdByOldId) {
        if (wiredData == null || newIdByOldId == null || newIdByOldId.isEmpty()) return wiredData;

        String trimmed = wiredData.trim();
        if (!trimmed.startsWith("{") && !trimmed.startsWith("[")) return wiredData;

        JsonElement root;
        try {
            root = JsonParser.parseString(trimmed);
        } catch (RuntimeException _) {
            return wiredData;
        }

        boolean[] changed = {false};
        JsonElement remapped = walk(root, "", newIdByOldId, changed);
        return changed[0] ? remapped.toString() : wiredData;
    }

    /** Whether a field of this name holds the tokens of variables: not their names, nor a text about them. */
    static boolean namesVariables(String field) {
        String name = field.toLowerCase(Locale.ROOT);
        if (name.endsWith("token") || name.endsWith("tokens")) return true;
        return name.contains("variable") && (name.endsWith("id") || name.endsWith("ids") || name.endsWith("variables"));
    }

    /** Whether a field of this name holds furni ids. */
    static boolean namesFurni(String field) {
        String name = field.toLowerCase(Locale.ROOT);
        if (!name.endsWith("id") && !name.endsWith("ids")) return false;
        if (name.equals("typeid")) return false;

        for (String other : OTHER_IDS) {
            if (name.contains(other)) return false;
        }
        for (String furni : FURNI_FIELDS) {
            if (name.contains(furni)) return true;
        }
        return false;
    }

    private static JsonElement walk(JsonElement element, String field, Map<Integer, Integer> ids, boolean[] changed) {
        if (element.isJsonObject()) {
            JsonObject copy = new JsonObject();
            for (Map.Entry<String, JsonElement> entry :
                    element.getAsJsonObject().entrySet()) {
                copy.add(entry.getKey(), walk(entry.getValue(), entry.getKey(), ids, changed));
            }
            return copy;
        }

        if (element.isJsonArray()) {
            JsonArray copy = new JsonArray();
            // The entries of a list of ids are ids; the objects of a list are looked at field by field.
            for (JsonElement entry : element.getAsJsonArray()) copy.add(walk(entry, field, ids, changed));
            return copy;
        }

        if (element.isJsonPrimitive()) {
            JsonPrimitive primitive = element.getAsJsonPrimitive();
            if (primitive.isString() && namesVariables(field)) {
                Matcher token = VARIABLE_TOKEN.matcher(primitive.getAsString());
                long id = token.matches() ? Long.parseLong(token.group(2)) : 0;
                Integer replacement = id > 0 && id <= Integer.MAX_VALUE ? ids.get((int) id) : null;
                if (replacement != null) {
                    changed[0] = true;
                    return new JsonPrimitive(token.group(1) + replacement);
                }
            } else if (primitive.isNumber() && namesFurni(field)) {
                double value = primitive.getAsDouble();
                if (value == Math.rint(value) && value > 0 && value <= Integer.MAX_VALUE) {
                    Integer replacement = ids.get((int) value);
                    if (replacement != null) {
                        changed[0] = true;
                        return new JsonPrimitive(replacement);
                    }
                }
            }
        }
        return element;
    }
}
