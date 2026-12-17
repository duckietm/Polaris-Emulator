package polaris.hotel.items.interactions.wired.extra;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredExtra;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.core.WiredExecutionOrderUtil;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredPointerVariableSupport;
import polaris.hotel.wired.core.WiredVariableLevelSystemSupport;
import polaris.hotel.wired.leaderboard.WiredLeaderboardCodec;
import polaris.hotel.wired.leaderboard.WiredLeaderboardConfig;
import polaris.hotel.wired.leaderboard.WiredLeaderboardSupport;
import polaris.hotel.wired.protocol.WiredOfficialVariableIds;
import polaris.hotel.wired.protocol.WiredVariableIds;
import polaris.messages.ServerMessage;
import polaris.messages.incoming.wired.WiredSaveException;

/**
 * Variable leaderboard addon (wf_xtra_var_leaderboard, official addon code 1005): a ranking panel of
 * the user variables it is stacked with, drawn in the room over the tile its config names. The box
 * only stores the official config ({@link WiredLeaderboardCodec}); the room's
 * {@link polaris.hotel.wired.leaderboard.WiredLeaderboardService} sends the panels and
 * their rows to the players.
 *
 * <p>The editor packet carries the official int params, the 17 text fields as the string param and
 * the 12 variable ids as the definition's variable ids, under the variable list's ids
 * ({@code user:<box id>}, {@code room:<box id>}, {@code "0"} for none). After the usual addon fields
 * comes the official editor context of type 8: the published overlay id, this tile and the variables
 * a leaderboard here can rank, under the same ids. A box stored with bare box ids reads as the same
 * variables and is written with the list ids on its next save.
 */
public class WiredExtraVariableLeaderboard extends InteractionWiredExtra implements WiredOfficialVariableIds {
    public static final int CODE = 1005;
    public static final int CONTEXT_TYPE = 8;

    private static final int MAX_CONTEXT_CHOICES = 50;

    /** The stored official config; null for a box nobody configured yet. */
    private WiredLeaderboardCodec.Stored stored;

    public WiredExtraVariableLeaderboard(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredExtraVariableLeaderboard(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    /** Whether the box has been saved with a config, and so is shown in the room. */
    public boolean isPublished() {
        return this.stored != null;
    }

    /** The box's config; a box nobody configured reads as the defaults at its own tile. */
    public WiredLeaderboardConfig getConfig() {
        if (this.stored != null) {
            WiredLeaderboardCodec.Decoded decoded = WiredLeaderboardCodec.decode(this.stored, this.getX(), this.getY());
            if (decoded.valid()) {
                return decoded.config();
            }
        }
        return WiredLeaderboardCodec.defaults(this.getX(), this.getY());
    }

    /**
     * The user variables a leaderboard on this tile can rank, in execution order: the plain (not
     * array) user variable boxes it is stacked with.
     */
    public List<WiredExtraUserVariable> getCandidates(Room room) {
        List<WiredExtraUserVariable> candidates = new ArrayList<>();
        if (room == null || room.getRoomSpecialTypes() == null) {
            return candidates;
        }
        Collection<InteractionWiredExtra> extras = room.getRoomSpecialTypes().getExtras(this.getX(), this.getY());
        if (extras == null || extras.isEmpty()) {
            return candidates;
        }
        for (InteractionWiredExtra extra : WiredExecutionOrderUtil.sort(extras)) {
            if (extra instanceof WiredExtraUserVariable variable && !variable.isArray()) {
                candidates.add(variable);
            }
        }
        return candidates;
    }

    /**
     * What a leaderboard on this tile ranks, in execution order: the plain user variable boxes it is stacked with
     * and the plain user variable references, which rank the shared variable's holders. AIR's editor offers what the
     * server lists here and filters only on target, persistence and pointers, so a reference (shared, so persisted)
     * is offered like a permanent variable.
     */
    public List<InteractionWiredExtra> getRankedVariables(Room room) {
        List<InteractionWiredExtra> ranked = new ArrayList<>();
        if (room == null || room.getRoomSpecialTypes() == null) {
            return ranked;
        }
        Collection<InteractionWiredExtra> extras = room.getRoomSpecialTypes().getExtras(this.getX(), this.getY());
        if (extras == null || extras.isEmpty()) {
            return ranked;
        }
        for (InteractionWiredExtra extra : WiredExecutionOrderUtil.sort(extras)) {
            if (isRankable(extra)) {
                ranked.add(extra);
            }
        }
        return ranked;
    }

    /** A plain (not array) user variable box, or a plain user variable reference. */
    public static boolean isRankable(InteractionWiredExtra extra) {
        if (extra instanceof WiredExtraUserVariable variable) {
            return !variable.isArray();
        }
        return extra instanceof WiredExtraVariableReference reference
                && reference.isUserReference()
                && !reference.isArrayDeclared();
    }

    /** The name a ranked variable box goes by in this room. */
    public static String nameOf(InteractionWiredExtra extra) {
        if (extra instanceof WiredExtraUserVariable variable) return variable.getVariableName();
        if (extra instanceof WiredExtraVariableReference reference) return reference.getVariableName();
        return "";
    }

    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        WiredLeaderboardCodec.Stored shown = this.stored != null
                ? this.stored
                : WiredLeaderboardCodec.encode(WiredLeaderboardCodec.defaults(this.getX(), this.getY()));
        message.appendBoolean(false);
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        // The official string fields; their variable ids go out as the definition's variable ids.
        message.appendString(this.stored != null ? this.stored.stringParam() : "");
        message.appendInt(shown.intParams().length);
        for (int param : shown.intParams()) {
            message.appendInt(param);
        }
        message.appendInt(0);
        message.appendInt(CODE);
        message.appendInt(0);
        message.appendInt(0);

        List<InteractionWiredExtra> candidates = this.getRankedVariables(room);
        int shownChoices = Math.min(candidates.size(), MAX_CONTEXT_CHOICES);
        message.appendInt(1);
        message.appendInt(CONTEXT_TYPE);
        message.appendInt(WiredLeaderboardSupport.overlayIdOf(room, this));
        message.appendInt(this.getX());
        message.appendInt(this.getY());
        message.appendInt(candidates.size());
        message.appendInt(shownChoices);
        for (int i = 0; i < shownChoices; i++) {
            InteractionWiredExtra variable = candidates.get(i);
            message.appendString(WiredLeaderboardCodec.userVariableId(Integer.toString(variable.getId())));
            message.appendString(nameOf(variable));
            // A reference names a shared variable, whose holders are saved like a permanent one's.
            message.appendBoolean(!(variable instanceof WiredExtraUserVariable user) || user.isPermanentAvailability());
            message.appendBoolean(
                    variable instanceof WiredExtraUserVariable user
                            ? user.hasValue()
                            : ((WiredExtraVariableReference) variable).hasValue());
            message.appendInt(WiredVariableLevelSystemSupport.getLevelSystem(room, variable) != null ? 1 : 0);
        }
    }

    @Override
    public String[] officialVariableIds() {
        return this.stored != null && this.stored.variableIds() != null ? this.stored.variableIds() : new String[0];
    }

    /** Title, description, column labels and display names go to the whole room; the literal (field 6) is a number. */
    private static WiredLeaderboardCodec.Stored filteredTexts(WiredLeaderboardCodec.Stored wire, GameClient author) {
        String[] fields = wire.stringParam().split("\t", -1);
        for (int i = 0; i < fields.length; i++) {
            if (i != 6) fields[i] = WiredExtraTextFilter.filter(fields[i], author);
        }
        return new WiredLeaderboardCodec.Stored(wire.intParams(), wire.variableIds(), String.join("\t", fields));
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) throws WiredSaveException {
        WiredLeaderboardCodec.Stored wire = WiredLeaderboardCodec.fromSave(
                settings.getIntParams(), settings.getStringParam(), settings.getVariableIds());
        if (wire == null || wire.stringParam().isEmpty()) {
            throw new WiredSaveException(errorKey("invalid_configuration"));
        }
        wire = filteredTexts(wire, gameClient);
        WiredLeaderboardCodec.Decoded decoded = WiredLeaderboardCodec.decode(wire, this.getX(), this.getY());
        if (!decoded.valid()) {
            throw new WiredSaveException(errorKey(decoded.error()));
        }
        // AIR's leaderboard picker leaves out pointers: a leaderboard is read without a running stack.
        Room savedRoom = settings.getRoom();
        if (savedRoom != null) {
            for (String variableId : wire.variableIds()) {
                if (WiredPointerVariableSupport.isPointer(savedRoom, WiredVariableIds.boxIdOf(variableId))) {
                    throw new WiredSaveException(WiredPointerVariableSupport.REQUIRES_EXECUTION_CONTEXT_ERROR);
                }
            }
        }
        this.stored = WiredLeaderboardCodec.encode(decoded.config());

        Room room = (gameClient != null && gameClient.getUser() != null)
                ? gameClient.getUser().getUserInfo().getCurrentRoom()
                : null;
        if (room != null) {
            WiredLeaderboardSupport.ensure(room);
        }
        return true;
    }

    @Override
    public String getWiredData() {
        if (this.stored == null) {
            return "";
        }
        return WiredManager.getGson()
                .toJson(new JsonData(this.stored.intParams(), this.stored.variableIds(), this.stored.stringParam()));
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        this.onPickUp();

        JsonData data = WiredExtraPayloadGuard.fromJson(set.getString("wired_data"), JsonData.class);
        if (data == null || data.intParams == null || data.variableIds == null || data.stringParam == null) {
            return;
        }
        WiredLeaderboardCodec.Stored loaded =
                new WiredLeaderboardCodec.Stored(data.intParams, data.variableIds, data.stringParam);
        WiredLeaderboardCodec.Decoded decoded = WiredLeaderboardCodec.decode(loaded, this.getX(), this.getY());
        if (decoded.valid() && !data.stringParam.isEmpty()) {
            this.stored = WiredLeaderboardCodec.encode(decoded.config());
        }

        if (room != null) {
            WiredLeaderboardSupport.ensure(room);
        }
    }

    @Override
    public void onPickUp() {
        this.stored = null;
    }

    @Override
    public void onWalk(RoomUnit roomUnit, Room room, Object[] objects) {}

    @Override
    public boolean hasConfiguration() {
        return true;
    }

    private static String errorKey(String error) {
        return "wiredfurni.error.variable_leaderboard." + (error != null ? error : "invalid_configuration");
    }

    static class JsonData {
        int[] intParams;
        String[] variableIds;
        String stringParam;

        JsonData(int[] intParams, String[] variableIds, String stringParam) {
            this.intParams = intParams;
            this.variableIds = variableIds;
            this.stringParam = stringParam;
        }
    }
}
