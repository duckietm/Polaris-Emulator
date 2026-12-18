package polaris.hotel.wiredofficial;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wired.triggers.WiredTriggerUserSaysKeyword;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.UserItem;

/**
 * The speech visibility action (wf_act_set_speech_visibility): while a "user says keyword" stack runs, the action
 * notes the line's audience and indicator colour here; the chat then sends the line only to that audience and the
 * speaker, with the colour as the chat packet's trailing {@code speechIndicatorColor}. A note is taken by the very line
 * that raised it and is dropped after {@link #TTL_MS} otherwise.
 */
public final class WiredSpeechVisibility {
    public static final String INVALID_COLOR = "wiredfurni.error.speech_visibility.invalid_color";
    /** AIR SpeechIndicatorColors: ids 0-8. */
    public static final int MAX_COLOR = 8;
    /** No indicator, as the chat packets write it. */
    public static final int NO_COLOR = -1;

    static final long TTL_MS = 2_000L;
    private static final Map<RoomUnit, Pending> PENDING = new WeakHashMap<>();

    private WiredSpeechVisibility() {}

    /** What a line is limited to: the room unit ids that see it and the indicator colour. */
    public record Visibility(Set<Integer> audience, int color) {
        public Visibility {
            audience = Set.copyOf(audience);
        }

        /** Whether the unit sees the line (the speaker always does). */
        public boolean sees(RoomUnit unit, RoomUnit speaker) {
            return unit != null && (unit == speaker || this.audience.contains(unit.getId()));
        }
    }

    private record Pending(String message, Set<Integer> audience, int color, long notedAt) {}

    public static boolean validColor(int color) {
        return color >= 0 && color <= MAX_COLOR;
    }

    /** Notes the audience of the speaker's current line; a second action on the same line widens it. */
    public static void note(RoomUnit speaker, String message, Set<Integer> audience, int color) {
        if (speaker == null || message == null || !validColor(color)) return;
        long now = System.nanoTime();
        synchronized (PENDING) {
            Pending previous = PENDING.get(speaker);
            Set<Integer> merged = new LinkedHashSet<>();
            if (previous != null && previous.message().equals(message) && !expired(previous, now)) {
                merged.addAll(previous.audience());
            }
            merged.addAll(audience);
            PENDING.put(speaker, new Pending(message, Set.copyOf(merged), color, now));
        }
    }

    /** Takes the note the speaker's line raised, or null when its stacks set no visibility. */
    public static Visibility take(RoomUnit speaker, String message) {
        if (speaker == null) return null;
        Pending pending;
        synchronized (PENDING) {
            pending = PENDING.remove(speaker);
        }
        if (pending == null
                || expired(pending, System.nanoTime())
                || !pending.message().equals(message)) return null;
        return new Visibility(pending.audience(), pending.color());
    }

    private static boolean expired(Pending pending, long now) {
        return now - pending.notedAt() > TTL_MS * 1_000_000L;
    }

    /** Whether a "user says keyword" trigger stands in the box's stack (wired context entry 12). */
    public static boolean hasKeywordTrigger(Room room, UserItem box) {
        if (room == null || box == null || room.getRoomSpecialTypes() == null) return false;
        for (InteractionWiredTrigger trigger : room.getRoomSpecialTypes().getTriggers(box.getX(), box.getY())) {
            if (trigger instanceof WiredTriggerUserSaysKeyword) return true;
        }
        return false;
    }
}
