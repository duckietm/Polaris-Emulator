package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wired.core.WiredValueVariable;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.hotel.wiredofficial.WiredRandomPicks;
import polaris.hotel.wiredofficial.WiredRuntimeErrors;
import polaris.hotel.wiredofficial.WiredTraxSounds;
import polaris.messages.outgoing.wiredofficial.WiredSamplePlayComposer;

/**
 * wf_act_play_trax_sound (AIR action 85): plays one trax sample to the room or to the user selection. Int params:
 * pack, sample operand (0 constant, 1 variable), constant sample 1-9, the variable's target, pack source (0 the
 * configured pack, which must be in the room; 1 the sound set furni of the first furni selection) and audience (0
 * everyone, 1 the first user selection). The variable is read through the second furni and user selections. Legacy
 * code 169.
 */
public class WiredEffectPlayTraxSound extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 169;

    static final int PACK = 0;
    static final int OPERAND = 1;
    static final int CONSTANT = 2;
    static final int VARIABLE_TARGET = 3;
    static final int PACK_SOURCE = 4;
    static final int AUDIENCE = 5;

    public WiredEffectPlayTraxSound(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectPlayTraxSound(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(
                new int[] {80, 0, 1, 0, 0, 0},
                new int[] {WiredSourceUtil.SOURCE_SELECTED, WiredSourceUtil.SOURCE_TRIGGER},
                new int[] {WiredSourceUtil.SOURCE_TRIGGER, WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        int pack = WiredOfficialBoxState.sentInt(settings, PACK);
        int operand = WiredOfficialBoxState.sentInt(settings, OPERAND);
        int packSource = WiredOfficialBoxState.sentInt(settings, PACK_SOURCE);
        int audience = WiredOfficialBoxState.sentInt(settings, AUDIENCE);
        if ((operand != 0 && operand != 1)
                || (packSource != 0 && packSource != 1)
                || (audience != 0 && audience != 1)) {
            throw new WiredSaveRefusedException(WiredTraxSounds.INVALID_CONFIGURATION);
        }
        if (operand == 0 && !WiredTraxSounds.validSample(WiredOfficialBoxState.sentInt(settings, CONSTANT))) {
            throw new WiredSaveRefusedException(WiredTraxSounds.INVALID_CONFIGURATION);
        }
        if (operand == 1) {
            String[] variables = settings.getVariableIds();
            boolean chosen = WiredVariableIds.present(variables)
                    && !WiredVariableIds.NONE.equals(variables[0])
                    && !variables[0].isBlank();
            if (!chosen) throw new WiredSaveRefusedException(WiredTraxSounds.INVALID_CONFIGURATION);
        }
        if (packSource == 0) {
            if (!WiredTraxSounds.validPack(pack)) {
                throw new WiredSaveRefusedException(WiredTraxSounds.INVALID_CONFIGURATION);
            }
            if (!WiredTraxSounds.inRoom(room, pack)) {
                throw new WiredSaveRefusedException(WiredTraxSounds.PACK_NOT_IN_ROOM);
            }
        } else if (WiredOfficialBoxState.sentPicksSource(settings, 0)) {
            boolean soundSet = false;
            for (UserItem item : WiredOfficialBoxState.sentItems(room, settings.getFurniIds())) {
                if (WiredTraxSounds.packOf(item) > 0) soundSet = true;
            }
            if (!soundSet) throw new WiredSaveRefusedException(WiredTraxSounds.INVALID_CONFIGURATION);
        }
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.SHOW_MESSAGE;
    }

    @Override
    public void execute(WiredContext ctx) {
        Room room = ctx.room();
        if (room == null) return;
        WiredOfficialBoxState state = this.state();

        int pack = 0;
        if (state.intParam(PACK_SOURCE) == 0) {
            pack = state.intParam(PACK);
            if (!WiredTraxSounds.inRoom(room, pack)) {
                WiredRuntimeErrors.send(room, WiredTraxSounds.PACK_NOT_IN_ROOM_ERROR);
                return;
            }
        } else {
            List<Integer> packs = new ArrayList<>();
            for (UserItem item : state.items(ctx, 0)) {
                int packOfItem = WiredTraxSounds.packOf(item);
                if (packOfItem > 0) packs.add(packOfItem);
            }
            Integer drawn = WiredRandomPicks.one(packs);
            if (drawn == null) return;
            pack = drawn;
        }

        Integer index = this.sampleIndex(ctx, room);
        if (index == null) return;
        int sampleId = WiredTraxSounds.sampleId(pack, index);
        if (sampleId <= 0) return;

        WiredSamplePlayComposer composer = new WiredSamplePlayComposer(room.getId(), sampleId);
        for (User user : this.audience(ctx, room)) {
            if (user.getClient() != null) user.getClient().sendResponse(composer);
        }
    }

    /** The sample index this run: the constant, or the variable's value; null (nothing plays) unless it is 1-9. */
    Integer sampleIndex(WiredContext ctx, Room room) {
        WiredOfficialBoxState state = this.state();
        if (state.intParam(OPERAND) != 1) {
            int constant = state.intParam(CONSTANT);
            return WiredTraxSounds.validSample(constant) ? constant : null;
        }
        int variableId = WiredVariableIds.boxIdOf(state.variableId());
        int furniSource = state.furniSource(1);
        if (furniSource == WiredOfficialBoxState.SOURCE_SECOND_PICKS) furniSource = WiredSourceUtil.SOURCE_SELECTED;
        Integer value = WiredRandomPicks.value(
                ctx,
                room,
                WiredValueVariable.normalizeTarget(state.intParam(VARIABLE_TARGET)),
                variableId,
                furniSource,
                state.pickedItems(room, 1),
                state.userSource(1));
        return value != null && WiredTraxSounds.validSample(value) ? value : null;
    }

    /** Who hears it: everyone in the room, or the players of the first user selection. */
    List<User> audience(WiredContext ctx, Room room) {
        List<User> users = new ArrayList<>();
        if (this.state().intParam(AUDIENCE) == 0) {
            for (User user : room.getUsers()) if (user != null) users.add(user);
            return users;
        }
        for (RoomUnit unit : this.state().users(ctx, 0)) {
            User user = room.getUser(unit);
            if (user != null && !users.contains(user)) users.add(user);
        }
        return users;
    }

    @Override
    public boolean requiresTriggeringUser() {
        WiredOfficialBoxState state = this.state();
        return (state.intParam(AUDIENCE) == 1 && state.userSource(0) == WiredSourceUtil.SOURCE_TRIGGER)
                || (state.intParam(OPERAND) == 1
                        && state.intParam(VARIABLE_TARGET) == WiredValueVariable.TARGET_USER
                        && state.userSource(1) == WiredSourceUtil.SOURCE_TRIGGER);
    }
}
