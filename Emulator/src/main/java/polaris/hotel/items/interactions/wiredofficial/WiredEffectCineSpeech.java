package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomWiredVariableCatalog;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredPointerVariableSupport;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredTextPlaceholderUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wiredofficial.WiredCinematic;
import polaris.hotel.wiredofficial.WiredCinematicSpeech;
import polaris.hotel.wiredofficial.WiredCinematicTarget;
import polaris.hotel.wiredofficial.WiredRandomPicks;
import polaris.hotel.wiredofficial.WiredVariableOperations;

/**
 * wf_act_cine_speech (AIR action 80): a cinematic speech bubble of each speaker for the viewers, whose camera must be
 * controlled. Int params: speakers are users, auto close on, its time ms (1000-60000), reveal the text gradually,
 * "next" button on, its delay ms (0-60000), completion operator, operand option (0 value, 1 variable; 0 for an operator
 * without operand), operand value, operand variable target, speaker side (0 left, 1 right) and the completion reasons
 * (bit 0 next, 1 timeout, 2 replaced, 3 closed by wired, 4 speaker left). The string is the text (at most {@link
 * #MAX_TEXT} characters and {@link #MAX_LINES} lines, saved through the word filter). Variables: the viewer's user variable the operator changes, then the operand's. Furni
 * selections: the speakers, the operand's reference; user selections: the viewers, the speakers, the operand's
 * reference. Legacy code 180.
 */
public class WiredEffectCineSpeech extends WiredCinematicEffect {
    public static final int LEGACY_CODE = 180;
    public static final int MAX_TEXT = 400;
    public static final String TOO_MUCH_TEXT = "wiredfurni.error.too_much_text";
    static final int MAX_LINES = 8;
    static final String TOO_MANY_NEWLINES = "wiredfurni.error.too_many_newlines";
    public static final String MISSING_VARIABLE = "wiredfurni.error.reference_not_found";

    static final int SPEAKERS_ARE_USERS = 0;
    static final int AUTO_CLOSE = 1;
    static final int AUTO_CLOSE_MS = 2;
    static final int REVEAL = 3;
    static final int NEXT = 4;
    static final int NEXT_MS = 5;
    static final int OPERATOR = 6;
    static final int OPERAND_OPTION = 7;
    static final int OPERAND = 8;
    static final int OPERAND_TARGET = 9;
    static final int SIDE = 10;
    static final int REASONS = 11;

    static final int SPEAKER_FURNI = 0;
    static final int OPERAND_FURNI = 1;
    static final int SPEAKER_USERS = 1;
    static final int OPERAND_USERS = 2;

    /** The longest a text gets once its placeholders are filled. */
    static final int MAX_SENT_TEXT = 1024;

    public WiredEffectCineSpeech(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectCineSpeech(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    int[] defaultInts() {
        return new int[] {0, 0, 4000, 0, 0, 1000, 0, 0, 0, 0, 0, 0};
    }

    @Override
    int[] defaultFurniSources() {
        return new int[] {WiredSourceUtil.SOURCE_SELECTED, WiredOfficialBoxState.SOURCE_SECOND_PICKS};
    }

    @Override
    int[] defaultUserSources() {
        return new int[] {WiredSourceUtil.SOURCE_TRIGGER, WiredSourceUtil.SOURCE_TRIGGER, WiredSourceUtil.SOURCE_TRIGGER
        };
    }

    @Override
    int[] normalize(int[] ints, WiredSettings settings, Room room) {
        String text = settings.getStringParam() == null ? "" : settings.getStringParam();
        if (text.length() > MAX_TEXT) {
            throw new WiredSaveRefusedException(TOO_MUCH_TEXT, Map.of("limit", String.valueOf(MAX_TEXT)));
        }
        if (text.chars().filter(c -> c == '\n').count() >= MAX_LINES) {
            throw new WiredSaveRefusedException(TOO_MANY_NEWLINES);
        }
        String filtered = filterLines(text);
        settings.setStringParam(filtered.length() > MAX_TEXT ? filtered.substring(0, MAX_TEXT) : filtered);
        int operator = WiredVariableOperations.normalize(ints[OPERATOR]);
        int option = WiredVariableOperations.isUnary(operator) ? 0 : bool(ints[OPERAND_OPTION]);
        int[] kept = {
            bool(ints[SPEAKERS_ARE_USERS]),
            bool(ints[AUTO_CLOSE]),
            clamp(ints[AUTO_CLOSE_MS], 1000, 60_000),
            bool(ints[REVEAL]),
            bool(ints[NEXT]),
            clamp(ints[NEXT_MS], 0, 60_000),
            operator,
            option,
            ints[OPERAND],
            WiredValueVariable.normalizeTarget(ints[OPERAND_TARGET]),
            bool(ints[SIDE]),
            ints[REASONS] & WiredCinematicSpeech.ALL_REASONS
        };
        if (kept[REASONS] != 0) {
            String[] variables = settings.getVariableIds();
            if (!writableUserVariable(room, variables)) throw new WiredSaveRefusedException(MISSING_VARIABLE);
            if (option == 1 && !WiredEffectCineDarkness.chosen(variables, 1)) {
                throw new WiredSaveRefusedException(MISSING_VARIABLE);
            }
        }
        return kept;
    }

    /** The text through the hotel's word filter, line by line, without a user: a filtered word never mutes the builder. */
    private static String filterLines(String text) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        WordFilter filter = environment == null ? null : environment.getWordFilter();
        if (filter == null || text.isEmpty()) return text;
        String[] lines = text.split("\n", -1);
        for (int i = 0; i < lines.length; i++) {
            String filtered = lines[i].isEmpty() ? null : filter.filter(lines[i], null);
            if (filtered != null) lines[i] = filtered;
        }
        return String.join("\n", lines);
    }

    /** Whether the save's first variable is a user variable of the room with a value that boxes may write. */
    static boolean writableUserVariable(Room room, String[] variables) {
        if (!WiredEffectCineDarkness.chosen(variables, 0)) return false;
        int target = WiredVariableIds.officialTargetOf(variables[0]);
        if (target != Integer.MIN_VALUE && target != RoomWiredVariableCatalog.TARGET_USER) return false;
        int boxId = WiredVariableIds.boxIdOf(variables[0]);
        if (boxId <= 0) return false;
        if (room == null || room.getUserVariableManager() == null) return false;
        WiredVariableDefinitionInfo definition = room.getUserVariableManager().getDefinitionInfo(boxId);
        return definition != null && definition.hasValue() && !definition.isReadOnly();
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredOfficialBoxState state = this.state();
        List<WiredCinematicTarget> speakers =
                this.targets(ctx, state.intParam(SPEAKERS_ARE_USERS) == 1, SPEAKER_FURNI, SPEAKER_USERS);
        if (speakers.isEmpty()) return;
        List<User> viewers = this.viewers(ctx, room);
        if (viewers.isEmpty()) return;

        int reasons = state.intParam(REASONS);
        int variableId = 0;
        Supplier<Integer> operand = () -> null;
        if (reasons != 0) {
            variableId = WiredPointerVariableSupport.resolve(ctx, room, WiredVariableIds.boxIdOf(state.variableId()));
            operand = () -> this.operand(ctx, room);
        }
        for (User viewer : viewers) {
            WiredCinematic.speak(
                    room,
                    viewer,
                    speakers,
                    new WiredCinematic.Speech(
                            state.intParam(AUTO_CLOSE) == 1 ? state.intParam(AUTO_CLOSE_MS) : 0,
                            state.intParam(REVEAL) == 1,
                            state.intParam(NEXT) == 1 ? state.intParam(NEXT_MS) : -1,
                            state.intParam(SIDE) == 1,
                            this.text(ctx, viewer),
                            reasons,
                            state.intParam(OPERATOR),
                            operand,
                            variableId));
        }
    }

    /** The operand, read when a bubble ends: the value, or the variable's (null when it has none). */
    Integer operand(WiredContext ctx, Room room) {
        WiredOfficialBoxState state = this.state();
        if (state.intParam(OPERAND_OPTION) != 1) return state.intParam(OPERAND);
        return WiredRandomPicks.value(
                ctx,
                room,
                state.intParam(OPERAND_TARGET),
                WiredVariableIds.boxIdOf(state.variableId2()),
                this.variableFurniSource(OPERAND_FURNI),
                this.sourcePicks(room, OPERAND_FURNI),
                state.userSource(OPERAND_USERS));
    }

    /** The text for one viewer: {@code %user%} is the viewer, then the stack's and the room's placeholders. */
    String text(WiredContext ctx, User viewer) {
        String text = this.state().text();
        if (text.contains("%user%")) {
            String name = viewer.getUserInfo() != null ? viewer.getUserInfo().getUsername() : "";
            text = text.replace("%user%", name == null ? "" : name);
        }
        if (text.contains("$(")) {
            String resolved = WiredTextPlaceholderUtil.applyUsernamePlaceholders(ctx, text);
            if (resolved != null) text = resolved;
        }
        return text.length() > MAX_SENT_TEXT ? text.substring(0, MAX_SENT_TEXT) : text;
    }

    @Override
    public boolean requiresTriggeringUser() {
        WiredOfficialBoxState state = this.state();
        return super.requiresTriggeringUser()
                || (state.intParam(SPEAKERS_ARE_USERS) == 1
                        && state.userSource(SPEAKER_USERS) == WiredSourceUtil.SOURCE_TRIGGER);
    }
}
