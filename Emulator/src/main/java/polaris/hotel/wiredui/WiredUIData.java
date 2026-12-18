package polaris.hotel.wiredui;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.messages.ClientMessage;
import polaris.messages.ServerMessage;

/**
 * The configuration of one Wired UI furni (AIR {@code WiredUIData}), as the configuration packets (9486 out, 2196
 * in) and the show packet (1271) carry it:
 *
 * <pre>
 * int furniId, short type, string windowGroup, string title, then per type
 *   0: string body, string primaryLabel
 *   1: string body, string primaryLabel, bool hasSecondary, [string secondaryLabel when hasSecondary]
 *   2: string body, string primaryLabel, string secondaryLabel
 *   3: int keyCount, int keyCode * keyCount, bool bindWasd, bool repeatTrigger
 *   5: string identifier, int optionCount, (string id, string text) * optionCount
 * </pre>
 *
 * The furni id is held as the furni's database id; the composers turn it into the id the client knows.
 */
public final class WiredUIData {
    /** The keys a new keyboard window offers: the four arrows and space. */
    static final int[] DEFAULT_KEYS = {37, 38, 39, 40, 32};
    /** More keys or options than this in a packet is not a window anyone built; the rest is not read. */
    static final int MAX_READ_ENTRIES = 64;

    private static final Gson GSON = new Gson();

    int furniId;
    int type;
    String windowGroup = "";
    String title = "";
    String body = "";
    String primaryLabel = "";
    String secondaryLabel = "";
    boolean hasSecondary;
    int[] keys = DEFAULT_KEYS.clone();
    boolean bindWasd = true;
    boolean repeatTrigger = true;
    String identifier = "";
    List<WiredUIOption> options = new ArrayList<>(List.of(new WiredUIOption("", "")));
    /** A packet that listed more keys or options than {@link #MAX_READ_ENTRIES}; never stored. */
    boolean oversized;

    WiredUIData() {}

    /** A window nobody configured yet: empty texts, the default keys, one empty option. */
    public static WiredUIData defaults(int furniId, int type) {
        WiredUIData data = new WiredUIData();
        data.furniId = furniId;
        data.type = type;
        data.hasSecondary = type == WiredUIType.CONFIRMATION;
        return data;
    }

    public int furniId() {
        return this.furniId;
    }

    public int type() {
        return this.type;
    }

    /** The window group; empty when the window has none (cutscenes never have one). */
    public String windowGroup() {
        return this.windowGroup;
    }

    public String title() {
        return this.title;
    }

    public String body() {
        return this.body;
    }

    public String primaryLabel() {
        return this.primaryLabel;
    }

    public String secondaryLabel() {
        return this.secondaryLabel;
    }

    /** Whether the window has a secondary button: always for a confirmation, by choice for a warning. */
    public boolean hasSecondary() {
        return this.type == WiredUIType.CONFIRMATION || (this.type == WiredUIType.WARNING && this.hasSecondary);
    }

    public int[] keys() {
        return this.keys.clone();
    }

    public boolean bindWasd() {
        return this.bindWasd;
    }

    public boolean repeatTrigger() {
        return this.repeatTrigger;
    }

    public String identifier() {
        return this.identifier;
    }

    public List<WiredUIOption> options() {
        return List.copyOf(this.options);
    }

    /** The prefix of this window's input identifiers. */
    public String inputPrefix() {
        return WiredUIType.inputPrefix(this.type, this.identifier);
    }

    /** The same configuration for another furni (a copy; the stored data is never handed out to change). */
    public WiredUIData withFurniId(int id) {
        WiredUIData copy = this.copy();
        copy.furniId = id;
        return copy;
    }

    WiredUIData copy() {
        WiredUIData copy = new WiredUIData();
        copy.furniId = this.furniId;
        copy.type = this.type;
        copy.windowGroup = this.windowGroup;
        copy.title = this.title;
        copy.body = this.body;
        copy.primaryLabel = this.primaryLabel;
        copy.secondaryLabel = this.secondaryLabel;
        copy.hasSecondary = this.hasSecondary;
        copy.keys = this.keys.clone();
        copy.bindWasd = this.bindWasd;
        copy.repeatTrigger = this.repeatTrigger;
        copy.identifier = this.identifier;
        copy.options = new ArrayList<>(this.options);
        copy.oversized = this.oversized;
        return copy;
    }

    /**
     * Reads a window from a packet positioned at its furni id. The furni id is left as the client sent it; the fields
     * its type does not send keep a new window's values.
     */
    public static WiredUIData read(ClientMessage packet) {
        WiredUIData data = new WiredUIData();
        data.furniId = packet.readInt();
        data.type = (short) packet.readShort();
        data.windowGroup = text(packet.readString());
        data.title = text(packet.readString());
        data.secondaryLabel = "";
        data.hasSecondary = false;

        switch (data.type) {
            case WiredUIType.NOTIFICATION -> {
                data.body = text(packet.readString());
                data.primaryLabel = text(packet.readString());
            }
            case WiredUIType.WARNING -> {
                data.body = text(packet.readString());
                data.primaryLabel = text(packet.readString());
                data.hasSecondary = packet.readBoolean();
                if (data.hasSecondary) data.secondaryLabel = text(packet.readString());
            }
            case WiredUIType.CONFIRMATION -> {
                data.body = text(packet.readString());
                data.primaryLabel = text(packet.readString());
                data.secondaryLabel = text(packet.readString());
                data.hasSecondary = true;
            }
            case WiredUIType.KEYBOARD -> {
                int count = packet.readInt();
                if (count < 0 || count > MAX_READ_ENTRIES) {
                    data.oversized = true;
                    return data;
                }
                data.keys = new int[count];
                for (int i = 0; i < count; i++) data.keys[i] = packet.readInt();
                data.bindWasd = packet.readBoolean();
                data.repeatTrigger = packet.readBoolean();
            }
            case WiredUIType.CUTSCENE -> {
                data.identifier = text(packet.readString());
                data.options = new ArrayList<>();
                int count = packet.readInt();
                if (count < 0 || count > MAX_READ_ENTRIES) {
                    data.oversized = true;
                    return data;
                }
                for (int i = 0; i < count; i++) {
                    data.options.add(new WiredUIOption(text(packet.readString()), text(packet.readString())));
                }
            }
            default -> {}
        }
        return data;
    }

    /** Writes the window of furni {@code furniId} (a database id; it goes out as the id the client knows). */
    public void write(ServerMessage message, int furniId) {
        message.appendInt(BuildersClubItemIds.toWire(furniId));
        message.appendShort(this.type);
        message.appendString(this.windowGroup);
        message.appendString(this.title);

        switch (this.type) {
            case WiredUIType.NOTIFICATION -> {
                message.appendString(this.body);
                message.appendString(this.primaryLabel);
            }
            case WiredUIType.WARNING -> {
                message.appendString(this.body);
                message.appendString(this.primaryLabel);
                message.appendBoolean(this.hasSecondary);
                if (this.hasSecondary) message.appendString(this.secondaryLabel);
            }
            case WiredUIType.CONFIRMATION -> {
                message.appendString(this.body);
                message.appendString(this.primaryLabel);
                message.appendString(this.secondaryLabel);
            }
            case WiredUIType.KEYBOARD -> {
                message.appendInt(this.keys.length);
                for (int key : this.keys) message.appendInt(key);
                message.appendBoolean(this.bindWasd);
                message.appendBoolean(this.repeatTrigger);
            }
            case WiredUIType.CUTSCENE -> {
                message.appendString(this.identifier);
                message.appendInt(this.options.size());
                for (WiredUIOption option : this.options) {
                    message.appendString(option.id());
                    message.appendString(option.text());
                }
            }
            default -> {}
        }
    }

    /**
     * The window as it is kept: a confirmation always has its second button, a cutscene has no window group, and
     * a dialog's or keyboard's fields that the type does not use are reset. Called after a save passed validation.
     */
    WiredUIData normalized() {
        WiredUIData data = this.copy();
        data.oversized = false;
        if (data.type == WiredUIType.CUTSCENE) {
            data.windowGroup = "";
        }
        if (data.type == WiredUIType.CONFIRMATION) {
            data.hasSecondary = true;
        } else if (data.type != WiredUIType.WARNING) {
            data.hasSecondary = false;
        }
        if (!data.hasSecondary) data.secondaryLabel = "";
        if (!WiredUIType.isDialog(data.type)) {
            data.body = "";
            data.primaryLabel = "";
            data.secondaryLabel = "";
        }
        if (data.type != WiredUIType.KEYBOARD) {
            data.keys = DEFAULT_KEYS.clone();
            data.bindWasd = true;
            data.repeatTrigger = true;
        }
        if (data.type != WiredUIType.CUTSCENE) {
            data.identifier = "";
            data.options = new ArrayList<>(List.of(new WiredUIOption("", "")));
        }
        return data;
    }

    /**
     * A copy with {@code filter} applied to each line of the texts players read: the title, the body, the button
     * labels and the option texts. The window group, the cutscene identifier and the option ids are names and stay.
     */
    WiredUIData withFilteredTexts(UnaryOperator<String> filter) {
        WiredUIData data = this.copy();
        data.title = filterLines(data.title, filter);
        data.body = filterLines(data.body, filter);
        data.primaryLabel = filterLines(data.primaryLabel, filter);
        data.secondaryLabel = filterLines(data.secondaryLabel, filter);
        List<WiredUIOption> options = new ArrayList<>();
        for (WiredUIOption option : data.options) {
            options.add(new WiredUIOption(option.id(), filterLines(option.text(), filter)));
        }
        data.options = options;
        return data;
    }

    private static String filterLines(String text, UnaryOperator<String> filter) {
        if (text == null || text.isEmpty()) return text;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            if (lines[i].isEmpty()) continue;
            String filtered = filter.apply(lines[i]);
            if (filtered != null) lines[i] = filtered;
        }
        return String.join("\n", lines);
    }

    /** The JSON kept in the furni's {@code wired_data}. */
    String toJson() {
        Stored stored = new Stored();
        stored.windowGroup = this.windowGroup;
        stored.title = this.title;
        stored.body = this.body;
        stored.primaryLabel = this.primaryLabel;
        stored.secondaryLabel = this.secondaryLabel;
        stored.hasSecondary = this.hasSecondary;
        stored.keys = this.keys.clone();
        stored.bindWasd = this.bindWasd;
        stored.repeatTrigger = this.repeatTrigger;
        stored.identifier = this.identifier;
        stored.options = new ArrayList<>();
        for (WiredUIOption option : this.options) stored.options.add(new String[] {option.id(), option.text()});
        return GSON.toJson(stored);
    }

    /**
     * The window stored in {@code json} for a furni of {@code type}; the defaults when nothing (or nothing readable)
     * is stored. The type always comes from the furni, never from the stored text.
     */
    static WiredUIData fromJson(String json, int furniId, int type) {
        WiredUIData data = defaults(furniId, type);
        if (json == null || json.isBlank() || !json.trim().startsWith("{")) return data;

        Stored stored;
        try {
            stored = GSON.fromJson(json, Stored.class);
        } catch (JsonParseException | IllegalStateException _) {
            return data;
        }
        if (stored == null) return data;

        data.windowGroup = text(stored.windowGroup);
        data.title = text(stored.title);
        data.body = text(stored.body);
        data.primaryLabel = text(stored.primaryLabel);
        data.secondaryLabel = text(stored.secondaryLabel);
        data.hasSecondary = stored.hasSecondary || type == WiredUIType.CONFIRMATION;
        if (stored.keys != null) {
            data.keys = Arrays.copyOf(stored.keys, Math.min(stored.keys.length, MAX_READ_ENTRIES));
        }
        data.bindWasd = stored.bindWasd;
        data.repeatTrigger = stored.repeatTrigger;
        data.identifier = text(stored.identifier);
        if (stored.options != null && !stored.options.isEmpty()) {
            data.options = new ArrayList<>();
            for (String[] option : stored.options) {
                if (data.options.size() >= MAX_READ_ENTRIES) break;
                if (option == null) continue;
                data.options.add(
                        new WiredUIOption(option.length > 0 ? option[0] : "", option.length > 1 ? option[1] : ""));
            }
            if (data.options.isEmpty()) data.options.add(new WiredUIOption("", ""));
        }
        return data;
    }

    private static String text(String value) {
        return value == null ? "" : value;
    }

    /** The stored form; the defaults of a new window where a field is missing. */
    private static final class Stored {
        String windowGroup = "";
        String title = "";
        String body = "";
        String primaryLabel = "";
        String secondaryLabel = "";
        boolean hasSecondary;
        int[] keys;
        boolean bindWasd = true;
        boolean repeatTrigger = true;
        String identifier = "";
        List<String[]> options;
    }
}
