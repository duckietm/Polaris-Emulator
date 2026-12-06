package polaris.messages.outgoing.rooms.items;

import java.util.Collection;
import polaris.hotel.items.interactions.InteractionMoodLight;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomMoodlightData;
import polaris.hotel.users.UserItem;
import polaris.messages.ServerMessage;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.Outgoing;

/**
 * The dimmer presets (AIR {@code ?_-J2Y?/?_-DL?}): preset count, selected preset, the presets, then whether the
 * dimmer is on and its item id.
 */
public class MoodLightDataComposer extends MessageComposer {
    private final Collection<RoomMoodlightData> moodLightData;
    private final boolean isOn;
    private final int itemId;

    /** Kept for plugins; reports the dimmer off with item id 0. */
    public MoodLightDataComposer(Collection<RoomMoodlightData> moodLightData) {
        this(moodLightData, false, 0);
    }

    public MoodLightDataComposer(Collection<RoomMoodlightData> moodLightData, boolean isOn, int itemId) {
        this.moodLightData = moodLightData;
        this.isOn = isOn;
        this.itemId = itemId;
    }

    /** The presets of {@code room}, with the on state and id of its dimmer (the first one, as rooms hold one). */
    public static MoodLightDataComposer forRoom(Room room) {
        UserItem dimmer = room.getRoomSpecialTypes().getItemsOfType(InteractionMoodLight.class).stream()
                .findFirst()
                .orElse(null);
        boolean isOn = dimmer != null && isEnabled(dimmer.getExtradata());
        return new MoodLightDataComposer(room.getMoodlightData().values(), isOn, dimmer != null ? dimmer.getId() : 0);
    }

    /** Whether dimmer extradata ({@code enabled ? 2 : 1, preset, type, colour, intensity}) says it is on. */
    static boolean isEnabled(String extradata) {
        int fields = extradata == null ? 0 : extradata.split(",").length;
        if (fields != 5 && fields != 6) return false;
        try {
            return RoomMoodlightData.fromString(extradata).isEnabled();
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    protected ServerMessage composeInternal() {
        this.response.init(Outgoing.MoodLightDataComposer);
        this.response.appendInt(3); // PresetCount

        int index = 1;
        for (RoomMoodlightData data : this.moodLightData) {
            if (data.isEnabled()) {
                this.response.appendInt(data.getId());
                index = -1;
                break;
            }
            index++;
        }

        if (index != -1) {
            this.response.appendInt(1);
        }

        int i = 1;
        for (RoomMoodlightData data : this.moodLightData) {
            this.response.appendInt(data.getId()); // Preset ID
            this.response.appendInt(data.isBackgroundOnly() ? 2 : 1); // Background only ? 2 : 1
            this.response.appendString(data.getColor()); // Color
            this.response.appendInt(data.getIntensity()); // Intensity
            i++;
        }

        for (; i <= 3; i++) {
            this.response.appendInt(i);
            this.response.appendInt(1);
            this.response.appendString("#000000");
            this.response.appendInt(255);
        }

        this.response.appendBoolean(this.isOn);
        this.response.appendInt(BuildersClubItemIds.toWire(this.itemId));

        // Octane's tail, after everything AIR reads: per preset whether it keeps the furniture lights unchanged.
        this.response.appendInt(3);
        int written = 0;
        for (RoomMoodlightData data : this.moodLightData) {
            if (written == 3) break;
            this.response.appendBoolean(data.keepsLights());
            written++;
        }
        for (; written < 3; written++) {
            this.response.appendBoolean(false);
        }

        return this.response;
    }

    public Collection<RoomMoodlightData> getMoodLightData() {
        return moodLightData;
    }

    public boolean isOn() {
        return isOn;
    }

    public int getItemId() {
        return itemId;
    }
}
