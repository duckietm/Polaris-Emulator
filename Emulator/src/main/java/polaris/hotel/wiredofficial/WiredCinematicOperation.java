package polaris.hotel.wiredofficial;

import java.util.Arrays;

/**
 * One operation of the wired cinematic camera packet (AIR 848): the code (the same number as the action box's
 * element code), its int params and, only for a speech (80), a text. The factories build each code's params in the
 * order AIR's {@code CinematicCameraController} reads them.
 */
public record WiredCinematicOperation(int code, int[] params, String text) {
    public static final int STOP = 70;
    public static final int SHAKE = 71;
    public static final int MOVE = 72;
    public static final int FOLLOW = 73;
    public static final int ZOOM = 74;
    public static final int FX = 75;
    public static final int CONTROL = 76;
    public static final int DARKNESS = 79;
    public static final int SPEECH = 80;
    public static final int CLOSE_SPEECH = 86;

    /** Object categories of a camera target or speaker: floor furni, wall furni, room unit (by room index). */
    public static final int CATEGORY_FLOOR = 10;

    public static final int CATEGORY_WALL = 20;
    public static final int CATEGORY_UNIT = 100;

    /** The control params (op 76) count: walk, chat, zoom, start zoom, zoom ms, interact, skip, bubbles, users, furni. */
    public static final int CONTROL_PARAMS = 10;

    public WiredCinematicOperation {
        params = params == null ? new int[0] : params.clone();
        text = code == SPEECH ? (text == null ? "" : text) : "";
    }

    @Override
    public int[] params() {
        return this.params.clone();
    }

    /** Op 76: takes (or updates) the camera control with the box's ten params as they are. */
    public static WiredCinematicOperation control(int[] controlParams) {
        return new WiredCinematicOperation(CONTROL, Arrays.copyOf(controlParams, CONTROL_PARAMS), "");
    }

    /** Op 70: gives the camera back, zooming back over {@code durationMs}; with {@code stopEffects} the fx end too. */
    public static WiredCinematicOperation stop(int durationMs, boolean stopEffects) {
        return new WiredCinematicOperation(STOP, new int[] {durationMs, stopEffects ? 1 : 0}, "");
    }

    /** Op 71: shakes the camera for {@code durationMs} by {@code strength} pixels. */
    public static WiredCinematicOperation shake(int durationMs, int strength) {
        return new WiredCinematicOperation(SHAKE, new int[] {durationMs, strength}, "");
    }

    /** Op 72: moves the camera to the target's position (thousandths of a tile) over {@code durationMs}. */
    public static WiredCinematicOperation move(int durationMs, int easing, WiredCinematicTarget target) {
        return new WiredCinematicOperation(
                MOVE,
                new int[] {durationMs, easing, target.x(), target.y(), target.z(), target.category(), target.id()},
                "");
    }

    /** Op 73: the camera follows the target. */
    public static WiredCinematicOperation follow(WiredCinematicTarget target) {
        return new WiredCinematicOperation(FOLLOW, new int[] {target.category(), target.id()}, "");
    }

    /** Op 74: zooms to {@code zoom} hundredths over {@code durationMs}. */
    public static WiredCinematicOperation zoom(int durationMs, int zoom) {
        return new WiredCinematicOperation(ZOOM, new int[] {durationMs, zoom}, "");
    }

    /** Op 75: a camera effect of {@code type} (0 lasts, else ms), {@code strength} percent, optional shake. */
    public static WiredCinematicOperation fx(int type, int durationMs, int strength, boolean shake) {
        return new WiredCinematicOperation(FX, new int[] {type, durationMs, strength, shake ? 1 : 0}, "");
    }

    /**
     * Op 79: darkness. {@code action} 0 enables or updates it, anything else fades it out; the spot lights the target
     * (id -1: no light, the whole room dark).
     */
    public static WiredCinematicOperation darkness(
            int action, int amount, int radius, int shape, int edge, int transition, WiredCinematicTarget spot) {
        int category = spot != null ? spot.category() : 0;
        int id = spot != null ? spot.id() : -1;
        return new WiredCinematicOperation(
                DARKNESS, new int[] {action, amount, radius, shape, edge, transition, category, id}, "");
    }

    /**
     * Op 80: a speech bubble of the speaker. {@code autoCloseMs} 0 never closes, {@code nextAfterMs} below 0 shows no
     * next button; the client answers with the speech id in 1992.
     */
    public static WiredCinematicOperation speech(
            WiredCinematicTarget speaker,
            int autoCloseMs,
            boolean reveal,
            int nextAfterMs,
            int speechId,
            boolean rightSide,
            String text) {
        return new WiredCinematicOperation(
                SPEECH,
                new int[] {
                    speaker.category(),
                    speaker.id(),
                    autoCloseMs,
                    reveal ? 1 : 0,
                    nextAfterMs,
                    speechId,
                    rightSide ? 1 : 0
                },
                text);
    }

    /** Op 86: closes the speaker's bubble. */
    public static WiredCinematicOperation closeSpeech(int category, int id) {
        return new WiredCinematicOperation(CLOSE_SPEECH, new int[] {category, id}, "");
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof WiredCinematicOperation operation
                && operation.code == this.code
                && Arrays.equals(operation.params, this.params)
                && operation.text.equals(this.text);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * this.code + Arrays.hashCode(this.params)) + this.text.hashCode();
    }

    @Override
    public String toString() {
        return this.code + Arrays.toString(this.params) + (this.code == SPEECH ? "\"" + this.text + "\"" : "");
    }
}
