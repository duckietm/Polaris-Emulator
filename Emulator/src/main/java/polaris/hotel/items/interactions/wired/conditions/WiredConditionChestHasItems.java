package polaris.hotel.items.interactions.wired.conditions;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.WiredPlatform;
import polaris.core.ConfigurationManager;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredCondition;
import polaris.hotel.items.interactions.wired.WiredComparison;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.items.interactions.wired.chest.ChestStorage;
import polaris.hotel.items.interactions.wired.chest.InteractionWiredChest;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredConditionType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredQuantifier;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.core.WiredVariableOperand;
import polaris.hotel.wired.protocol.WiredOfficialQuantifier;
import polaris.hotel.wired.protocol.WiredOfficialSources;
import polaris.hotel.wired.protocol.WiredOfficialVariableIds;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.messages.ServerMessage;

/**
 * Chest Has X Items (furni classname {@code wf_cnd_chest_has_items}). Passes when the contents
 * (currency + furni) of each selected {@link InteractionWiredChest}, or of at least one of them by the quantifier,
 * compare to an amount.
 *
 * <p>That amount can be a number you type or the current value of a variable, which is what the
 * official calls a value-or-variable section - a threshold that moves with the game instead of being
 * fixed when the box was saved. As AIR's ChestHasAmount the variable is a furni, user, global or
 * context one (official targets 0, 1, -10, -20), read on the furni of furni slot 1 or the users of user slot 0; a box
 * saved before those slots reads it on the triggering furni or user.
 *
 * <p>Official layout: {@code [value, valueIsVariable, variable target, comparison]}, the variable as the
 * first variable id. A box saved before this existed has two ints and no token, so it reads as a
 * constant and behaves exactly as it did; one saved with the user / room choice keeps it (user 1,
 * global -10). When the mode is variable and the variable cannot be read, the condition fails rather
 * than falling back to a number nobody chose.
 *
 * <p>The chests come from AIR's one furni source slot ({@code mergedSelections [[1, 0]]}, titled
 * {@code sources.furni.title.chests}): the picks by default, or the trigger, a selector or a signal. A box saved
 * before the slot has no source and keeps reading its picks.
 */
public class WiredConditionChestHasItems extends InteractionWiredCondition
        implements WiredOfficialSources, WiredOfficialVariableIds, WiredOfficialQuantifier {
    public static final WiredConditionType type = WiredConditionType.CHEST_HAS_ITEMS;

    static final int AMOUNT_CONSTANT = 0;
    static final int AMOUNT_VARIABLE = 1;
    static final int TARGET_USER = 0;
    static final int TARGET_ROOM = 3;

    private static final String CUSTOM_TOKEN_PREFIX = "custom:";
    static final String REQUIRE_CHESTS = "wiredfurni.error.require_chests";
    static final int DEFAULT_CHEST_SOURCE = WiredSourceUtil.SOURCE_SELECTED;
    static final int DEFAULT_REFERENCE_SOURCE = WiredSourceUtil.SOURCE_TRIGGER;

    private final List<Integer> chestIds = new ArrayList<>();
    /** Where the chests come from: the picks (100), the trigger, a selector or a signal. */
    private int furniSource = DEFAULT_CHEST_SOURCE;
    /** Whose variable the amount is read on: a furni source (101 the second picks) or a user source. */
    private int referenceFurniSource = DEFAULT_REFERENCE_SOURCE;

    private int referenceUserSource = DEFAULT_REFERENCE_SOURCE;
    /** The second picks; sent by the definition writer. */
    private final List<Integer> referencePicks = new ArrayList<>();

    static final int QUANTIFIER_ANY = 1;
    private int quantifier = 0;

    private int amount = 1;
    private int comparison = WiredComparison.GREATER_EQUAL;
    private int amountMode = AMOUNT_CONSTANT;
    private int amountTarget = TARGET_ROOM;
    private String amountVariableToken = "";
    /** The official target the variable is read on (0 furni, 1 user, -10 global, -20 context). */
    private int valueTarget = WiredValueVariable.TARGET_GLOBAL;

    public WiredConditionChestHasItems(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredConditionChestHasItems(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public boolean evaluate(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return false;

        List<Integer> totals = new ArrayList<>();
        List<InteractionWiredChest> seen = new ArrayList<>();
        for (UserItem item : this.resolveChests(ctx, room)) {
            if (!(item instanceof InteractionWiredChest chest) || seen.contains(chest)) continue;
            seen.add(chest);
            // Wired only reaches a chest whose owner upgraded it to answer wired.
            totals.add(
                    chest.answersWired()
                            ? chest.getContents().total(ChestStorage.KIND_CURRENCY)
                                    + chest.getContents().total(ChestStorage.KIND_FURNI)
                            : 0);
        }
        // With no chest to check Habbo passes, whatever the comparison.
        if (totals.isEmpty()) {
            return true;
        }
        return matches(totals, this.resolveAmount(ctx, room), this.comparison, this.quantifier);
    }

    /** Compares each count on its own; all of them have to match, or with the "at least one" quantifier any. */
    static boolean matches(List<Integer> counts, Integer threshold, int comparison, int quantifier) {
        if (threshold == null) return false;
        List<Boolean> results = new ArrayList<>();
        for (int count : counts) results.add(WiredComparison.compare(count, threshold, comparison));
        return WiredQuantifier.fold(results, quantifier != QUANTIFIER_ANY);
    }

    /** The furni of the source slot: the picked chests, or what the trigger, a selector or a signal hands over. */
    private List<UserItem> resolveChests(WiredContext ctx, Room room) {
        if (this.furniSource == WiredSourceUtil.SOURCE_SELECTED) {
            List<UserItem> picked = new ArrayList<>();
            for (Integer id : this.chestIds) {
                UserItem item = room.getUserItem(id);
                if (item != null) picked.add(item);
            }
            return WiredSourceUtil.resolveItems(ctx, WiredSourceUtil.SOURCE_SELECTED, picked);
        }
        return WiredSourceUtil.resolveItems(ctx, this.furniSource, new ArrayList<>());
    }

    /** The official furni sources this slot takes; anything else reads as the picks. */
    static int normalizeSource(int value) {
        return switch (value) {
            case WiredSourceUtil.SOURCE_TRIGGER,
                    WiredSourceUtil.SOURCE_SELECTED,
                    WiredSourceUtil.SOURCE_SELECTOR,
                    WiredSourceUtil.SOURCE_SIGNAL -> value;
            default -> DEFAULT_CHEST_SOURCE;
        };
    }

    @Override
    public int[] officialFurniSources() {
        return new int[] {this.furniSource, this.referenceFurniSource};
    }

    @Override
    public int[] officialUserSources() {
        return new int[] {this.referenceUserSource};
    }

    /** The typed number, or the current value of the chosen variable; null when it cannot be read. */
    private Integer resolveAmount(WiredContext ctx, Room room) {
        if (this.amountMode != AMOUNT_VARIABLE) {
            return this.amount;
        }

        return readReference(
                ctx,
                room,
                this.valueTarget,
                customItemId(this.amountVariableToken),
                this.referenceFurniSource,
                this.chestIds,
                this.referencePicks,
                this.referenceUserSource);
    }

    /** The variable's value on the reference the box names: furni source 100 its first picks, 101 its second. */
    static Integer readReference(
            WiredContext ctx,
            Room room,
            int target,
            int variableId,
            int furniSource,
            List<Integer> firstPicks,
            List<Integer> secondPicks,
            int userSource) {
        boolean second = furniSource == WiredVariableOperand.SOURCE_SECONDARY_SELECTED;
        List<UserItem> picked = new ArrayList<>();
        for (Integer id : second ? secondPicks : firstPicks) {
            UserItem item = room.getUserItem(id);
            if (item != null) picked.add(item);
        }
        return WiredValueVariable.read(
                ctx,
                room,
                target,
                variableId,
                second ? WiredSourceUtil.SOURCE_SELECTED : furniSource,
                picked,
                userSource);
    }

    /** A furni source the variable reference takes; anything else reads as the triggering furni. */
    static int normalizeReferenceSource(int value) {
        return value == WiredVariableOperand.SOURCE_SECONDARY_SELECTED || normalizeSource(value) == value
                ? value
                : DEFAULT_REFERENCE_SOURCE;
    }

    /** The variable id the dialog sends: the first variable id, or (older clients) the token in the string. */
    static String variableTokenOf(WiredSettings settings) {
        String[] variableIds = settings.getVariableIds();
        String raw =
                (variableIds != null && variableIds.length > 0 && variableIds[0] != null && !variableIds[0].isBlank())
                        ? variableIds[0]
                        : settings.getStringParam();
        String token = normalizeToken(raw);
        if (token.isEmpty() || token.startsWith(CUSTOM_TOKEN_PREFIX)) {
            return token;
        }
        // The variable list's id (room:12), or a bare box id from an older client.
        int id = WiredVariableIds.boxIdOf(token);
        return id > 0 ? CUSTOM_TOKEN_PREFIX + id : "";
    }

    /** Our stored user / room choice as the official target. */
    static int officialTargetOf(int amountTarget) {
        return amountTarget == TARGET_USER ? WiredValueVariable.TARGET_USER : WiredValueVariable.TARGET_GLOBAL;
    }

    @Override
    public String[] officialVariableIds() {
        int id = customItemId(this.amountVariableToken);
        return id > 0 ? new String[] {WiredVariableIds.toWire(this.valueTarget, id)} : new String[0];
    }

    /** Tokens are {@code custom:<itemId>}; anything else names no variable this box can read. */
    private static int customItemId(String token) {
        if (token == null || !token.startsWith(CUSTOM_TOKEN_PREFIX)) {
            return 0;
        }

        try {
            return Integer.parseInt(token.substring(CUSTOM_TOKEN_PREFIX.length()));
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        int[] params = settings.getIntParams();
        this.amount = (params.length > 0) ? Math.max(0, params[0]) : 1;
        this.amountMode = ((params.length > 1) && params[1] == AMOUNT_VARIABLE) ? AMOUNT_VARIABLE : AMOUNT_CONSTANT;
        this.valueTarget =
                WiredValueVariable.normalizeTarget((params.length > 2) ? params[2] : WiredValueVariable.TARGET_GLOBAL);
        this.amountTarget = this.valueTarget == WiredValueVariable.TARGET_USER ? TARGET_USER : TARGET_ROOM;
        this.comparison = (params.length > 3) ? WiredComparison.normalize(params[3]) : WiredComparison.GREATER_EQUAL;
        this.amountVariableToken = variableTokenOf(settings);
        this.furniSource = normalizeSource(settings.furniSource(0, DEFAULT_CHEST_SOURCE));
        this.referenceFurniSource = normalizeReferenceSource(settings.furniSource(1, DEFAULT_REFERENCE_SOURCE));
        this.referenceUserSource = settings.userSource(0, DEFAULT_REFERENCE_SOURCE);
        this.quantifier = normalizeChestQuantifier(settings.getQuantifierCode());

        // A variable amount that names no variable would silently behave as a constant, so it is
        // refused at the door instead of being saved as something the dialog did not say.
        if (this.amountMode == AMOUNT_VARIABLE && customItemId(this.amountVariableToken) <= 0) {
            return false;
        }

        return this.selectChests(settings);
    }

    /**
     * Keeps the selected chests, no more of them than the hotel lets a wired box select; a picked furni
     * that is not a chest refuses the save with Habbo's text.
     */
    private boolean selectChests(WiredSettings settings) {
        int[] furniIds = (settings.getFurniIds() != null) ? settings.getFurniIds() : new int[0];
        ConfigurationManager config = WiredPlatform.configuration();
        int cap = (config == null) ? Integer.MAX_VALUE : config.getInt("hotel.wired.furni.selection.count");
        int[] references = (settings.getFurniIds2() != null) ? settings.getFurniIds2() : new int[0];
        if (furniIds.length > cap || references.length > cap) {
            return false;
        }

        Room room = (WiredPlatform.gameEnvironment() == null)
                ? null
                : WiredPlatform.gameEnvironment().getRoomManager().getRoom(this.getRoomId());
        if (room == null) {
            return false;
        }

        // Habbo refuses a picked furni that is not a chest; an id the room no longer knows (picked up
        // meanwhile) is simply left out.
        List<Integer> chests = new ArrayList<>();
        for (int id : furniIds) {
            UserItem item = room.getUserItem(id);
            if (item instanceof InteractionWiredChest) {
                chests.add(id);
            } else if (item != null) {
                throw new WiredSaveRefusedException(REQUIRE_CHESTS);
            }
        }
        this.chestIds.clear();
        this.chestIds.addAll(chests);
        this.referencePicks.clear();
        for (int id : references) {
            if (room.getUserItem(id) != null && !this.referencePicks.contains(id)) this.referencePicks.add(id);
        }
        return true;
    }

    @Override
    public WiredConditionType getType() {
        return type;
    }

    @Override
    public String getWiredData() {
        JsonData data = new JsonData(
                this.amount,
                this.comparison,
                this.chestIds,
                this.amountMode,
                this.amountTarget,
                this.amountVariableToken,
                this.valueTarget,
                this.furniSource,
                this.quantifier);
        if (this.referenceFurniSource != DEFAULT_REFERENCE_SOURCE)
            data.referenceFurniSource = this.referenceFurniSource;
        if (this.referenceUserSource != DEFAULT_REFERENCE_SOURCE) data.referenceUserSource = this.referenceUserSource;
        if (!this.referencePicks.isEmpty()) data.referencePicks = new ArrayList<>(this.referencePicks);
        return WiredManager.getGson().toJson(data);
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.onPickUp();

        String wiredData = set.getString("wired_data");
        if (wiredData == null || !wiredData.startsWith("{")) return;

        JsonData data = WiredManager.getGson().fromJson(wiredData, JsonData.class);
        if (data == null) return;

        this.amount = Math.max(0, data.amount);
        this.comparison = WiredComparison.normalize(data.comparison);
        this.amountMode = (data.amountMode == AMOUNT_VARIABLE) ? AMOUNT_VARIABLE : AMOUNT_CONSTANT;
        this.amountTarget = (data.amountTarget == TARGET_USER) ? TARGET_USER : TARGET_ROOM;
        // Boxes saved with the user / room choice read their variable where they did.
        this.valueTarget = (data.valueTarget != null)
                ? WiredValueVariable.normalizeTarget(data.valueTarget)
                : officialTargetOf(this.amountTarget);
        this.amountVariableToken = normalizeToken(data.amountVariableToken);
        if (data.chestIds != null) {
            this.chestIds.addAll(data.chestIds);
        }
        // Saved before the source slot: the picks, as the box always read them.
        this.furniSource = (data.furniSource != null) ? normalizeSource(data.furniSource) : DEFAULT_CHEST_SOURCE;
        if (data.referenceFurniSource != null)
            this.referenceFurniSource = normalizeReferenceSource(data.referenceFurniSource);
        if (data.referenceUserSource != null) this.referenceUserSource = data.referenceUserSource;
        if (data.referencePicks != null) this.referencePicks.addAll(data.referencePicks);
        this.quantifier = (data.quantifier != null) ? normalizeChestQuantifier(data.quantifier) : 0;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        message.appendInt(WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(this.chestIds.size());
        for (Integer id : this.chestIds) {
            message.appendInt(id);
        }
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString("");
        // Official layout: [value, valueIsVariable, variable target (0 furni, 1 user, -10 global, -20
        // context), comparison]; the chests are the picks, the variable the first variable id.
        message.appendInt(4);
        message.appendInt(this.amount);
        message.appendInt(this.amountMode);
        message.appendInt(this.valueTarget);
        message.appendInt(this.comparison);
        message.appendInt(0);
        message.appendInt(this.getType().code);
        message.appendInt(0);
        message.appendInt(0);
    }

    @Override
    public void onPickUp() {
        this.chestIds.clear();
        this.amount = 1;
        this.comparison = WiredComparison.GREATER_EQUAL;
        this.amountMode = AMOUNT_CONSTANT;
        this.amountTarget = TARGET_ROOM;
        this.amountVariableToken = "";
        this.valueTarget = WiredValueVariable.TARGET_GLOBAL;
        this.furniSource = DEFAULT_CHEST_SOURCE;
        this.referenceFurniSource = DEFAULT_REFERENCE_SOURCE;
        this.referenceUserSource = DEFAULT_REFERENCE_SOURCE;
        this.referencePicks.clear();
        this.quantifier = 0;
    }

    @Override
    public int officialQuantifierCode() {
        return this.quantifier;
    }

    /** AIR opens the chest conditions with the furni quantifier and keeps 0, 1 or 2; 1 asks for at least one. */
    static int normalizeChestQuantifier(int value) {
        return (value >= 0 && value <= 2) ? value : 0;
    }

    /** Normalises the token the dialog sends; a blank one simply names no variable. */
    private static String normalizeToken(String token) {
        return (token == null) ? "" : token.trim();
    }

    static class JsonData {
        int amount;
        int comparison;
        List<Integer> chestIds;
        int amountMode;
        int amountTarget;
        String amountVariableToken;
        Integer valueTarget;
        Integer furniSource;
        Integer quantifier;
        Integer referenceFurniSource;
        Integer referenceUserSource;
        List<Integer> referencePicks;

        public JsonData(
                int amount,
                int comparison,
                List<Integer> chestIds,
                int amountMode,
                int amountTarget,
                String amountVariableToken,
                Integer valueTarget,
                Integer furniSource,
                Integer quantifier) {
            this.amount = amount;
            this.comparison = comparison;
            this.chestIds = chestIds;
            this.amountMode = amountMode;
            this.amountTarget = amountTarget;
            this.amountVariableToken = amountVariableToken;
            this.valueTarget = valueTarget;
            this.furniSource = furniSource;
            this.quantifier = quantifier;
        }
    }
}
