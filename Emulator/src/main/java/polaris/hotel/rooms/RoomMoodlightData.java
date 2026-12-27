package polaris.hotel.rooms;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

public class RoomMoodlightData {
    private int id;
    private boolean enabled;
    private boolean backgroundOnly;
    private String color;
    private int intensity;
    /** The room is coloured but its furniture lights (sprites drawn additively or as screen) are left unchanged. */
    private boolean keepLights;

    public RoomMoodlightData(int id, boolean enabled, boolean backgroundOnly, String color, int intensity) {
        this(id, enabled, backgroundOnly, color, intensity, false);
    }

    public RoomMoodlightData(
            int id, boolean enabled, boolean backgroundOnly, String color, int intensity, boolean keepLights) {
        this.id = id;
        this.enabled = enabled;
        this.backgroundOnly = backgroundOnly;
        this.color = color;
        this.intensity = intensity;
        this.keepLights = keepLights;
    }

    /** The three presets of a room that saved none yet, new for each room: shared ones carried a setting to every room. */
    static Int2ObjectMap<RoomMoodlightData> defaults() {
        Int2ObjectMap<RoomMoodlightData> presets = new Int2ObjectOpenHashMap<>();
        for (int id = 1; id <= 3; id++) {
            RoomMoodlightData data = fromString("");
            data.setId(id);
            presets.put(id, data);
        }
        return presets;
    }

    public static RoomMoodlightData fromString(String s) {
        String[] data = s.split(",");

        if (data.length == 5 || data.length == 6) {
            return new RoomMoodlightData(
                    Integer.parseInt(data[1]),
                    data[0].equalsIgnoreCase("2"),
                    data[2].equalsIgnoreCase("2"),
                    data[3],
                    Integer.parseInt(data[4]),
                    data.length == 6 && data[5].equals("1"));
        } else {
            return new RoomMoodlightData(1, true, true, "#000000", 255);
        }
    }

    public int getId() {
        return this.id;
    }

    public void setId(int id) {
        this.id = id;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }

    public boolean isBackgroundOnly() {
        return this.backgroundOnly;
    }

    public void setBackgroundOnly(boolean backgroundOnly) {
        this.backgroundOnly = backgroundOnly;
    }

    public String getColor() {
        return this.color;
    }

    public void setColor(String color) {
        this.color = color;
    }

    public int getIntensity() {
        return this.intensity;
    }

    public void setIntensity(int intensity) {
        this.intensity = intensity;
    }

    public boolean keepsLights() {
        return this.keepLights;
    }

    public void setKeepLights(boolean keepLights) {
        this.keepLights = keepLights;
    }

    /**
     * {@code enabled ? 2 : 1, preset, background only ? 2 : 1, colour, intensity}, and a sixth field {@code 1} only
     * when the furniture lights are kept, so a dimmer without the flag keeps the classic five fields.
     */
    public String toString() {
        return (this.enabled ? 2 : 1) + "," + this.id + "," + (this.backgroundOnly ? 2 : 1) + "," + this.color + ","
                + this.intensity + (this.keepLights ? ",1" : "");
    }
}
