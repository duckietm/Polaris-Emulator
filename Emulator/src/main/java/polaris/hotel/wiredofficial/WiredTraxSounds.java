package polaris.hotel.wiredofficial;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import polaris.hotel.items.SoundTrack;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.TraxManager;
import polaris.hotel.users.UserItem;

/**
 * The trax sound packs of wf_act_play_trax_sound: AIR's packs 80, 81 and 1-72, nine samples each, and where a pack is
 * "in the room" (a placed sound set furni {@code sound_set_<pack>}, or a song of the room's playlist using its samples).
 */
public final class WiredTraxSounds {
    public static final String INVALID_CONFIGURATION = "wiredfurni.error.trax_sound.invalid_configuration";
    public static final String PACK_NOT_IN_ROOM = "wiredfurni.error.trax_sound.pack_not_in_room";
    /** Runtime error key (without {@code room.error.wired.}). */
    public static final String PACK_NOT_IN_ROOM_ERROR = "trax_pack_not_in_room";

    /** AIR's pack ids, in its order (the default is the first). */
    public static final List<Integer> PACK_IDS = packIds();

    public static final int SAMPLES_PER_PACK = 9;
    private static final String SOUND_SET_PREFIX = "sound_set_";

    private WiredTraxSounds() {}

    private static List<Integer> packIds() {
        Integer[] ids = new Integer[74];
        ids[0] = 80;
        ids[1] = 81;
        for (int pack = 1; pack <= 72; pack++) ids[pack + 1] = pack;
        return List.of(ids);
    }

    public static boolean validPack(int pack) {
        return PACK_IDS.contains(pack);
    }

    public static boolean validSample(int index) {
        return index >= 1 && index <= SAMPLES_PER_PACK;
    }

    /** AIR getSampleId: {@code (pack - 1) * 9 + index} for packs 1-72, 737.. for 80 and 746.. for 81; 0 if invalid. */
    public static int sampleId(int pack, int index) {
        if (!validPack(pack) || !validSample(index)) return 0;
        if (pack == 80) return 737 + index - 1;
        if (pack == 81) return 746 + index - 1;
        return (pack - 1) * SAMPLES_PER_PACK + index;
    }

    /** The pack a sample belongs to, 0 for none. */
    public static int packOfSample(int sampleId) {
        if (sampleId >= 1 && sampleId <= 72 * SAMPLES_PER_PACK) return (sampleId - 1) / SAMPLES_PER_PACK + 1;
        if (sampleId >= 737 && sampleId <= 745) return 80;
        if (sampleId >= 746 && sampleId <= 754) return 81;
        return 0;
    }

    /** The pack of a sound set furni ({@code sound_set_<pack>}), 0 for any other furni. */
    public static int packOf(UserItem item) {
        if (item == null || item.getBaseItem() == null || item.getBaseItem().getName() == null) return 0;
        String name = item.getBaseItem().getName().toLowerCase(Locale.ROOT);
        if (!name.startsWith(SOUND_SET_PREFIX)) return 0;
        try {
            int pack = Integer.parseInt(name.substring(SOUND_SET_PREFIX.length()));
            return validPack(pack) ? pack : 0;
        } catch (NumberFormatException _) {
            return 0;
        }
    }

    /** Whether the pack is in the room: a placed sound set furni of it, or a playlist song using its samples. */
    public static boolean inRoom(Room room, int pack) {
        if (room == null || !validPack(pack)) return false;
        if (placed(room.getFloorItems(), pack) || placed(room.getWallItems(), pack)) return true;
        TraxManager trax = room.getTraxManager();
        List<SoundTrack> songs = trax != null ? trax.soundTrackList() : null;
        if (songs == null) return false;
        for (SoundTrack song : songs) {
            if (song != null && songUsesPack(song.getData(), pack)) return true;
        }
        return false;
    }

    private static boolean placed(Collection<UserItem> items, int pack) {
        if (items == null) return false;
        for (UserItem item : items) if (packOf(item) == pack) return true;
        return false;
    }

    /** Whether a song's track data ({@code layer:sample,length;sample,length:layer:...}) uses a sample of the pack. */
    static boolean songUsesPack(String data, int pack) {
        if (data == null || data.isEmpty()) return false;
        for (String part : data.split(":")) {
            if (part.indexOf(',') < 0) continue;
            for (String note : part.split(";")) {
                int comma = note.indexOf(',');
                if (comma <= 0) continue;
                try {
                    if (packOfSample(Integer.parseInt(note.substring(0, comma).trim())) == pack) return true;
                } catch (NumberFormatException _) {
                    // Not a note.
                }
            }
        }
        return false;
    }
}
