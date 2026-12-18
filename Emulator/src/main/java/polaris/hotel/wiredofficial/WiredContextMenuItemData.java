package polaris.hotel.wiredofficial;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import java.util.Arrays;
import java.util.regex.Pattern;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wired.protocol.WiredVariableTargets;

/**
 * The settings of one wf_xtra_context_menu_item (AIR add-on 2004), exactly as AIR's editor writes them.
 *
 * <p>String param {@code buttonId \t buttonText}. 50 int params: 0 the menu type (0 furni, 1 user), 1-42 the three
 * visibility and three enable predicates interleaved (visibility 0, enable 0, visibility 1, ...; 7 ints each: active,
 * mode, target, comparator, reference kind, constant, reference target), 43 floor, 44 wall, 45 player, 46 pet, 47 bot,
 * 48 player scope, 49 pet scope. 12 variable ids and 12 user sources, the same interleaving, two per predicate
 * (variable, reference). Immutable; reading never throws.
 */
public final class WiredContextMenuItemData {
    public static final int MENU_FURNI = 0;
    public static final int MENU_USER = 1;

    public static final int INT_COUNT = 50;
    public static final int VARIABLE_COUNT = 12;
    public static final int MAX_PREDICATES = 3;
    public static final int MAX_BUTTON_ID = 32;
    public static final int MAX_TEXT = 100;

    public static final int MODE_EXISTS = 0;
    public static final int MODE_ABSENT = 1;
    public static final int MODE_MATCHES = 2;
    public static final int REFERENCE_CONSTANT = 0;
    public static final int REFERENCE_VARIABLE = 1;

    public static final int SCOPE_EVERYONE = 0;
    public static final int SCOPE_SAME_TEAM = 1;
    public static final int SCOPE_EXCEPT_ME = 2;
    public static final int SCOPE_ONLY_ME = 3;
    public static final int SCOPE_OTHER_TEAMS = 4;
    public static final int PET_ALL = 0;
    public static final int PET_MINE = 1;
    public static final int PET_NOT_MINE = 2;

    static final int FLOOR = 43;
    static final int WALL = 44;
    static final int PLAYER = 45;
    static final int PET = 46;
    static final int BOT = 47;
    static final int PLAYER_SCOPE = 48;
    static final int PET_SCOPE = 49;

    public static final String INVALID_ID = "wiredfurni.error.context_menu.invalid_id";
    public static final String INVALID_TEXT = "wiredfurni.error.context_menu.invalid_text";
    public static final String INVALID_PREDICATE = "wiredfurni.error.context_menu.invalid_predicate";
    public static final String DUPLICATE_ID = "wiredfurni.error.context_menu.duplicate_id";
    public static final String INVALID_RESTRICTIONS = "wiredfurni.error.context_menu.invalid_restrictions";

    private static final Pattern BUTTON_ID = Pattern.compile("[A-Za-z0-9_]{1," + MAX_BUTTON_ID + "}");
    private static final Gson GSON = new Gson();
    private static final int[] DEFAULT_INTS = defaultInts();

    /** Which block a predicate is in. */
    public enum Block {
        VISIBILITY,
        ENABLED
    }

    /** One predicate: its 7 ints, its two variable tokens ({@code custom:<id>} / {@code internal:<key>}) and sources. */
    public record Predicate(
            boolean active,
            int mode,
            int target,
            int comparator,
            int referenceKind,
            int constant,
            int referenceTarget,
            String token,
            String referenceToken,
            int userSource,
            int referenceUserSource) {}

    private final int[] ints;
    private final String buttonId;
    private final String buttonText;
    private final String[] tokens;
    private final int[] userSources;

    private WiredContextMenuItemData(int[] ints, String buttonId, String buttonText, String[] tokens, int[] users) {
        this.ints = ints;
        this.buttonId = buttonId;
        this.buttonText = buttonText;
        this.tokens = tokens;
        this.userSources = users;
    }

    /** A new box: a user menu for every kind of unit and furni, no conditions, no button. */
    public static WiredContextMenuItemData empty() {
        String[] tokens = new String[VARIABLE_COUNT];
        Arrays.fill(tokens, "");
        return new WiredContextMenuItemData(DEFAULT_INTS.clone(), "", "", tokens, new int[VARIABLE_COUNT]);
    }

    /** The default int params of a fresh box (the editor's "reset to default"). */
    public static int[] defaultIntParams() {
        return DEFAULT_INTS.clone();
    }

    /** The settings of a save, as sent: fewer ints are padded from the defaults; variable ids become tokens. */
    public static WiredContextMenuItemData fromSave(int[] ints, String stringParam, String[] variableIds, int[] users) {
        String[] tokens = new String[VARIABLE_COUNT];
        for (int i = 0; i < VARIABLE_COUNT; i++) tokens[i] = WiredVariableIds.tokenAt(variableIds, i);
        return of(ints, stringParam, tokens, users);
    }

    private static WiredContextMenuItemData of(int[] ints, String stringParam, String[] tokens, int[] users) {
        int[] sized = Arrays.copyOf(DEFAULT_INTS, INT_COUNT);
        if (ints != null) System.arraycopy(ints, 0, sized, 0, Math.min(ints.length, INT_COUNT));
        String text = stringParam == null ? "" : stringParam;
        int tab = text.indexOf('\t');
        String id = tab < 0 ? text : text.substring(0, tab);
        String label = tab < 0 ? "" : text.substring(tab + 1);
        String[] keptTokens = new String[VARIABLE_COUNT];
        int[] keptUsers = new int[VARIABLE_COUNT];
        for (int i = 0; i < VARIABLE_COUNT; i++) {
            keptTokens[i] = tokens != null && i < tokens.length && tokens[i] != null ? tokens[i] : "";
            keptUsers[i] = users != null && i < users.length ? users[i] : WiredSourceUtil.SOURCE_TRIGGER;
        }
        return new WiredContextMenuItemData(sized, id, label, keptTokens, keptUsers);
    }

    /**
     * The save's first problem as an official error key, null when it may be saved. Checks the button id, the text,
     * the restrictions and the predicates; the room checks (variables, duplicate ids) are the caller's
     * ({@link WiredContextMenus#saveRefusal}).
     */
    String shapeRefusal() {
        if (!this.buttonId.isEmpty() && !BUTTON_ID.matcher(this.buttonId).matches()) return INVALID_ID;
        if ((!this.buttonId.isEmpty() && this.buttonText.trim().isEmpty())
                || this.buttonText.length() > MAX_TEXT
                || this.buttonText.indexOf('\t') >= 0
                || this.buttonText.indexOf('\r') >= 0
                || this.buttonText.indexOf('\n') >= 0) {
            return INVALID_TEXT;
        }
        int menu = this.ints[0];
        if (menu != MENU_FURNI && menu != MENU_USER) return INVALID_RESTRICTIONS;
        if (!flag(FLOOR) || !flag(WALL) || !flag(PLAYER) || !flag(PET) || !flag(BOT)) return INVALID_RESTRICTIONS;
        int playerScope = this.ints[PLAYER_SCOPE];
        int petScope = this.ints[PET_SCOPE];
        if (playerScope < SCOPE_EVERYONE || playerScope > SCOPE_OTHER_TEAMS) return INVALID_RESTRICTIONS;
        if (petScope < PET_ALL || petScope > PET_NOT_MINE) return INVALID_RESTRICTIONS;
        if (menu == MENU_FURNI ? !(floor() || wall()) : !(players() || pets() || bots())) return INVALID_RESTRICTIONS;
        return null;
    }

    private boolean flag(int index) {
        return this.ints[index] == 0 || this.ints[index] == 1;
    }

    /** The predicate {@code index} (0-2) of a block. */
    public Predicate predicate(Block block, int index) {
        int b = block == Block.VISIBILITY ? 0 : 1;
        int offset = 1 + (b + 2 * index) * 7;
        int slot = 2 * b + 4 * index;
        return new Predicate(
                this.ints[offset] != 0,
                this.ints[offset + 1],
                this.ints[offset + 2],
                this.ints[offset + 3],
                this.ints[offset + 4],
                this.ints[offset + 5],
                this.ints[offset + 6],
                this.tokens[slot],
                this.tokens[slot + 1],
                this.userSources[slot],
                this.userSources[slot + 1]);
    }

    public int menuType() {
        return this.ints[0] == MENU_FURNI ? MENU_FURNI : MENU_USER;
    }

    public boolean isUserMenu() {
        return this.menuType() == MENU_USER;
    }

    /** An item without a button id is inactive: it never shows. */
    public boolean isActive() {
        return !this.buttonId.isEmpty();
    }

    public String buttonId() {
        return this.buttonId;
    }

    public String buttonText() {
        return this.buttonText;
    }

    public String stringParam() {
        return this.buttonId + "\t" + this.buttonText;
    }

    public boolean floor() {
        return this.ints[FLOOR] == 1;
    }

    public boolean wall() {
        return this.ints[WALL] == 1;
    }

    public boolean players() {
        return this.ints[PLAYER] == 1;
    }

    public boolean pets() {
        return this.ints[PET] == 1;
    }

    public boolean bots() {
        return this.ints[BOT] == 1;
    }

    public int playerScope() {
        return this.ints[PLAYER_SCOPE];
    }

    public int petScope() {
        return this.ints[PET_SCOPE];
    }

    public int[] intParams() {
        return this.ints.clone();
    }

    /** The user sources of the 12 merged sources; a furni menu only reads the viewer. */
    public int[] userSources() {
        int[] sources = new int[VARIABLE_COUNT];
        for (int i = 0; i < VARIABLE_COUNT; i++) {
            sources[i] = this.isUserMenu() && this.userSources[i] == WiredSourceUtil.SOURCE_CLICKED_USER
                    ? WiredSourceUtil.SOURCE_CLICKED_USER
                    : WiredSourceUtil.SOURCE_TRIGGER;
        }
        return sources;
    }

    /** The 12 variable ids as the official definition carries them ({@code n} for an empty slot). */
    public String[] officialVariableIds() {
        String[] ids = new String[VARIABLE_COUNT];
        for (int i = 0; i < VARIABLE_COUNT; i++) {
            int offset = 1 + (i / 2) * 7;
            int target = this.ints[offset + (i % 2 == 0 ? 2 : 6)];
            String id = this.tokens[i].isEmpty() ? "" : WiredVariableIds.toWire(target, this.tokens[i]);
            ids[i] = id.isEmpty() ? WiredVariableIds.NONE : id;
        }
        return ids;
    }

    /** The data with the user sources a menu may use and the targets it offers kept, nothing else changed. */
    WiredContextMenuItemData normalized() {
        return new WiredContextMenuItemData(
                this.ints.clone(), this.buttonId, this.buttonText, this.tokens.clone(), this.userSources());
    }

    public String toJson() {
        Stored stored = new Stored();
        stored.intParams = this.ints.clone();
        stored.text = this.stringParam();
        stored.variables = this.tokens.clone();
        stored.userSources = this.userSources.clone();
        return GSON.toJson(stored);
    }

    /** Stored data; anything unreadable is a box nobody configured. */
    public static WiredContextMenuItemData fromJson(String json) {
        if (json == null || !json.trim().startsWith("{")) return empty();
        Stored stored;
        try {
            stored = GSON.fromJson(json, Stored.class);
        } catch (JsonParseException | IllegalStateException | NumberFormatException _) {
            return empty();
        }
        if (stored == null) return empty();
        WiredContextMenuItemData data = of(stored.intParams, stored.text, stored.variables, stored.userSources);
        // Stored rows that no longer pass the shape checks show nothing rather than something unchecked.
        return data.shapeRefusal() == null ? data.normalized() : empty();
    }

    private static int[] defaultInts() {
        int[] ints = new int[INT_COUNT];
        ints[0] = MENU_USER;
        for (int p = 0; p < 2 * MAX_PREDICATES; p++) {
            int offset = 1 + p * 7;
            ints[offset + 2] = WiredVariableTargets.OFFICIAL_USER;
            ints[offset + 3] = 1; // "="
            ints[offset + 6] = WiredVariableTargets.OFFICIAL_GLOBAL;
        }
        ints[FLOOR] = 1;
        ints[WALL] = 1;
        ints[PLAYER] = 1;
        ints[PET] = 1;
        ints[BOT] = 1;
        return ints;
    }

    private static final class Stored {
        int[] intParams;
        String text;
        String[] variables;
        int[] userSources;
    }
}
