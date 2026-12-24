package polaris.hotel.wiredofficial;

import java.util.function.Supplier;

/**
 * One open cinematic speech bubble of a viewer: its id (op 80 param 5, echoed in 1992), its speaker, and what the box
 * does when it ends: the completion reasons of its mask apply {@code operator} with {@code operand} to the viewer's
 * user variable {@code variableId} (0: no variable). It closes itself after {@code autoCloseMs} (0: never) and offers next
 * after {@code nextAfterMs} (-1: never).
 */
public record WiredCinematicSpeech(
        int speechId,
        int category,
        int speakerId,
        int reasonMask,
        int operator,
        Supplier<Integer> operand,
        int variableId,
        int autoCloseMs,
        int nextAfterMs,
        long openedAt) {
    /** Completion reasons, as the bits of the speech box's mask (int param 11). */
    public static final int REASON_NEXT = 1;

    public static final int REASON_TIMEOUT = 1 << 1;
    public static final int REASON_REPLACED = 1 << 2;
    public static final int REASON_CLOSED = 1 << 3;
    public static final int REASON_SPEAKER_LEFT = 1 << 4;
    public static final int ALL_REASONS =
            REASON_NEXT | REASON_TIMEOUT | REASON_REPLACED | REASON_CLOSED | REASON_SPEAKER_LEFT;

    /** 1992's result as a reason bit: 0 next, 1 timeout, 2 cancel (speaker missing or gone); 0 for anything else. */
    public static int reasonOfResult(int result) {
        return switch (result) {
            case 0 -> REASON_NEXT;
            case 1 -> REASON_TIMEOUT;
            case 2 -> REASON_SPEAKER_LEFT;
            default -> 0;
        };
    }

    /** Whether the client may end the bubble for the reason at {@code now}. */
    boolean mayEnd(int reason, long now) {
        return switch (reason) {
            case REASON_NEXT -> this.nextAfterMs >= 0 && now - this.openedAt >= this.nextAfterMs;
            case REASON_TIMEOUT -> this.autoCloseMs > 0 && now - this.openedAt >= this.autoCloseMs;
            default -> true;
        };
    }

    /** Whether the bubble's speaker is that object. */
    public boolean spokenBy(int otherCategory, int otherId) {
        return this.category == otherCategory && this.speakerId == otherId;
    }

    /** Whether ending for {@code reason} changes the viewer's variable. */
    public boolean appliesOn(int reason) {
        return this.variableId > 0 && reason != 0 && (this.reasonMask & reason) != 0;
    }
}
