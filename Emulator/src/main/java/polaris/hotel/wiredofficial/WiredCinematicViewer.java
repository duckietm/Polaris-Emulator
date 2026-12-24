package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * The cinematic state of one player in one room: whether WIRED controls their camera and with which op 76 params, the
 * camera effects and darkness that are on, and their open speech bubbles (at most {@link #MAX_OPEN_SPEECHES}).
 */
final class WiredCinematicViewer {
    static final int MAX_OPEN_SPEECHES = 20;

    static final int WALK = 0;
    static final int CHAT = 1;
    static final int ZOOM_BACK_MS = 4;
    static final int INTERACT = 5;
    static final int SKIP = 6;
    static final int ROOM_BUBBLES = 7;

    /** The camera effects that only work while the camera is controlled (dizziness, flash, blur). */
    static final Set<Integer> FX_NEEDING_CONTROL = Set.of(2, 3, 9);

    static final int FX_CLEAR = 8;

    private boolean controlled;
    private int[] control = new int[WiredCinematicOperation.CONTROL_PARAMS];
    private final Set<Integer> fx = new TreeSet<>();
    private boolean darkness;
    private final LinkedHashMap<Integer, WiredCinematicSpeech> speeches = new LinkedHashMap<>();

    /** What opening a bubble did: refused at the limit, or opened (with the bubble of that speaker it replaced). */
    record Opened(boolean refused, WiredCinematicSpeech replaced) {}

    synchronized boolean controlled() {
        return this.controlled;
    }

    /** Op 76 param {@code index} while controlled; 0 otherwise. */
    synchronized int control(int index) {
        return this.controlled && index >= 0 && index < this.control.length ? this.control[index] : 0;
    }

    synchronized void takeControl(int[] params) {
        this.controlled = true;
        this.control = Arrays.copyOf(params, WiredCinematicOperation.CONTROL_PARAMS);
    }

    /** Op 70: the camera goes back and every bubble closes; with {@code stopEffects} the effects and darkness end. */
    synchronized List<WiredCinematicSpeech> release(boolean stopEffects) {
        this.controlled = false;
        this.control = new int[WiredCinematicOperation.CONTROL_PARAMS];
        this.fx.removeAll(FX_NEEDING_CONTROL);
        if (stopEffects) {
            this.fx.clear();
            this.darkness = false;
        }
        List<WiredCinematicSpeech> closed = new ArrayList<>(this.speeches.values());
        this.speeches.clear();
        return closed;
    }

    /** Op 75: a type at a strength (0 fades it out); clear ends them all. */
    synchronized void fx(int type, int strength) {
        if (type == FX_CLEAR) {
            this.fx.clear();
        } else if (strength <= 0) {
            this.fx.remove(type);
        } else {
            this.fx.add(type);
        }
    }

    synchronized Set<Integer> activeFx() {
        return Set.copyOf(this.fx);
    }

    synchronized void darkness(boolean on) {
        this.darkness = on;
    }

    synchronized boolean darkness() {
        return this.darkness;
    }

    /** Opens a bubble; a bubble of the same speaker is replaced, a new one past the limit is refused. */
    synchronized Opened open(WiredCinematicSpeech speech) {
        WiredCinematicSpeech replaced = null;
        Iterator<WiredCinematicSpeech> open = this.speeches.values().iterator();
        while (open.hasNext()) {
            WiredCinematicSpeech existing = open.next();
            if (existing.spokenBy(speech.category(), speech.speakerId())) {
                replaced = existing;
                open.remove();
                break;
            }
        }
        if (replaced == null && this.speeches.size() >= MAX_OPEN_SPEECHES) return new Opened(true, null);
        this.speeches.put(speech.speechId(), speech);
        return new Opened(false, replaced);
    }

    /** Takes the speaker's bubbles out (closed by op 86, or the speaker left). */
    synchronized List<WiredCinematicSpeech> closeSpeaker(int category, int speakerId) {
        List<WiredCinematicSpeech> closed = new ArrayList<>();
        Iterator<WiredCinematicSpeech> open = this.speeches.values().iterator();
        while (open.hasNext()) {
            WiredCinematicSpeech existing = open.next();
            if (existing.spokenBy(category, speakerId)) {
                closed.add(existing);
                open.remove();
            }
        }
        return closed;
    }

    /**
     * Takes the bubble out as completed by the client; null for an unknown or already completed id, or a reason the
     * bubble cannot end for yet.
     */
    synchronized WiredCinematicSpeech complete(int speechId, int reason, long now) {
        WiredCinematicSpeech speech = this.speeches.get(speechId);
        return speech != null && speech.mayEnd(reason, now) ? this.speeches.remove(speechId) : null;
    }

    synchronized int openSpeeches() {
        return this.speeches.size();
    }

    synchronized boolean idle() {
        return !this.controlled && this.speeches.isEmpty() && this.fx.isEmpty() && !this.darkness;
    }
}
