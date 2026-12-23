package polaris.hotel.items.interactions.wiredui;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.WiredTriggerType;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredui.WiredUIInputs;
import polaris.hotel.wiredui.WiredUISupport;
import polaris.messages.ServerMessage;

/**
 * wf_trg_ui_input (AIR trigger 33): a player sent one of the listed inputs ({@code confirmation.primary},
 * {@code keyboard.key_space}, {@code cutscene.quiz.yes}) from the window of a picked Wired UI furni. The list is the
 * box's string param, tab separated, 1 to 10 identifiers; the editor's choices come in wired context entry 10.
 */
public class WiredTriggerUIInput extends InteractionWiredTrigger {
    public static final int CODE = 33;

    private volatile List<Integer> picks = List.of();
    private volatile List<String> inputs = List.of();
    /** The windows are always the picks; read by the definition writer as the official furni source. */
    @SuppressWarnings("unused")
    private final int furniSource = WiredSourceUtil.SOURCE_SELECTED;

    public WiredTriggerUIInput(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredTriggerUIInput(int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    public WiredTriggerType getType() {
        return WiredTriggerType.CUSTOM;
    }

    @Override
    public boolean matches(UserItem triggerItem, WiredEvent event) {
        return WiredUISupport.isInputEvent(event, this.picks, this.inputs);
    }

    @Deprecated
    @Override
    public boolean execute(RoomUnit roomUnit, Room room, Object[] stuff) {
        return false;
    }

    @Override
    public boolean isTriggeredByRoomUnit() {
        return true;
    }

    @Override
    public void serializeWiredData(ServerMessage message, Room room) {
        message.appendBoolean(false);
        WiredUIBoxData.writePicks(message, this.picks, room, WiredManager.MAXIMUM_FURNI_SELECTION);
        message.appendInt(this.getBaseItem().getSpriteId());
        message.appendInt(this.getId());
        message.appendString(String.join("\t", this.inputs));
        message.appendInt(0);
        message.appendInt(0);
        message.appendInt(CODE);
        message.appendInt(0);
    }

    @Override
    public boolean saveData(WiredSettings settings) {
        return this.saveData(settings, null);
    }

    @Override
    public boolean saveData(WiredSettings settings, GameClient gameClient) {
        Room room = settings.getRoom();
        String refusal = WiredUISupport.pickRefusal(room, settings.getFurniIds());
        if (refusal != null) throw new WiredSaveRefusedException(refusal);
        List<String> identifiers = WiredUIInputs.parseTriggerInputs(settings.getStringParam());
        if (identifiers == null
                || (room != null && !WiredUISupport.inputOptions(room).containsAll(identifiers)))
            throw new WiredSaveRefusedException(WiredUISupport.INPUTS_INVALID);

        this.picks = List.copyOf(WiredUIBoxData.picks(settings.getFurniIds()));
        this.inputs = identifiers;
        // The client hides an unlisted input's window itself, so it has to learn the new list.
        WiredUISupport.refreshEnvironment(room);
        return true;
    }

    @Override
    public String getWiredData() {
        WiredUIBoxData data = new WiredUIBoxData();
        data.itemIds = new ArrayList<>(this.picks);
        data.inputs = new ArrayList<>(this.inputs);
        return data.toJson();
    }

    @Override
    public void loadWiredData(ResultSet set, Room room) throws SQLException {
        WiredUIBoxData data = WiredUIBoxData.parse(set.getString("wired_data"));
        this.picks = List.copyOf(new LinkedHashSet<>(data.itemIds));
        List<String> stored = new ArrayList<>();
        for (String input : new LinkedHashSet<>(data.inputs)) {
            if (WiredUIInputs.isIdentifierShape(input) && stored.size() < WiredUIInputs.MAX_TRIGGER_INPUTS) {
                stored.add(input);
            }
        }
        this.inputs = List.copyOf(stored);
    }

    @Override
    public void onPickUp() {
        this.picks = List.of();
        this.inputs = List.of();
    }

    /** The picked windows, by furni id. */
    public List<Integer> getPicks() {
        return this.picks;
    }

    /** The input identifiers the box listens for. */
    public List<String> getInputs() {
        return this.inputs;
    }
}
