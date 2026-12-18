package polaris.hotel.items.interactions.wiredofficial;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.Set;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.wired.WiredSaveRefusedException;
import polaris.hotel.items.interactions.wired.WiredSettings;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.wired.WiredEffectType;
import polaris.hotel.wired.core.WiredContext;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredSourceUtil;
import polaris.hotel.wiredofficial.WiredSpeechVisibility;

/**
 * wf_act_set_speech_visibility (AIR action 82): stacked with "user says keyword", the line that triggered it is seen
 * only by the users of the selection (and the speaker), with the indicator colour of int param 0 (0-8). Whispers and
 * lines the trigger hides keep their behaviour. Runs without delay. Legacy code 166.
 */
public class WiredEffectSetSpeechVisibility extends WiredOfficialEffect {
    public static final int LEGACY_CODE = 166;

    public WiredEffectSetSpeechVisibility(ResultSet set, Item baseItem) throws SQLException {
        super(set, baseItem);
    }

    public WiredEffectSetSpeechVisibility(
            int id, int userId, Item item, String extradata, int limitedStack, int limitedSells) {
        super(id, userId, item, extradata, limitedStack, limitedSells);
    }

    @Override
    int legacyCode() {
        return LEGACY_CODE;
    }

    @Override
    WiredOfficialBoxState newState() {
        return new WiredOfficialBoxState(new int[] {0}, new int[0], new int[] {WiredSourceUtil.SOURCE_TRIGGER});
    }

    @Override
    boolean allowsDelay() {
        return false;
    }

    @Override
    void validate(WiredSettings settings, Room room) {
        if (!WiredSpeechVisibility.validColor(WiredOfficialBoxState.sentInt(settings, 0))) {
            throw new WiredSaveRefusedException(WiredSpeechVisibility.INVALID_COLOR);
        }
    }

    @Override
    public WiredEffectType getType() {
        return WiredEffectType.SHOW_MESSAGE;
    }

    @Override
    public void execute(WiredContext ctx) {
        WiredEvent event = ctx.event();
        if (ctx.room() == null || event == null || event.getType() != WiredEvent.Type.USER_SAYS) return;
        RoomUnit speaker = event.getActor().orElse(null);
        String message = event.getText().orElse(null);
        if (speaker == null || message == null) return;
        Set<Integer> audience = new LinkedHashSet<>();
        for (RoomUnit unit : this.state().users(ctx, 0)) audience.add(unit.getId());
        WiredSpeechVisibility.note(speaker, message, audience, this.state().intParam(0));
    }
}
