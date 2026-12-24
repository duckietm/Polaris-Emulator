package polaris.hotel.wiredofficial;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomPlayTestSupport;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.rooms.WiredVariableDefinitionInfo;
import polaris.hotel.rooms.variables.RoomUserVariableManager;
import polaris.hotel.rooms.variables.UserVariableHolders;
import polaris.hotel.users.User;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.outgoing.wiredofficial.CinematicOperationsComposer;

/**
 * The server side of the wired cinematic camera: per room and player the camera control and its op 76 params, the
 * effects, darkness and open speech bubbles; the operations (848) go to the selected viewers only.
 *
 * <ul>
 *   <li>While WIRED controls a player's camera the room unit carries {@link #CAMERA_CONTROLLED_KEY} (read by walk to
 *       furni), and walking, chatting and using furni are refused unless the control allows them.
 *   <li>Shake, move, follow, zoom, speech and close speech need the control; for a viewer without it they are skipped
 *       and reported as {@code room.error.wired.camera_not_controlled}. The dizziness, flash and blur effects too.
 *   <li>A speech bubble ends once: next, timeout or cancel (1992), replaced by a new bubble of its speaker, closed by
 *       op 86 or op 70, or its speaker left. A reason in the box's mask changes the viewer's user variable.
 *   <li>A skip (628) is accepted from a controlled player whose control allows it, or who may change the room's wired
 *       and is not in playtest; the camera is released (op 70), then the skip triggers fire for that player.
 * </ul>
 *
 * <p>The state is dropped when the player leaves the room or disconnects and when the room unloads.
 */
public final class WiredCinematic {
    /** Room unit flag set while WIRED controls the user's camera (wf_act_user_walk_to_furni reads it). */
    public static final String CAMERA_CONTROLLED_KEY = "wired.camera_controlled";
    /** Runtime error keys, without {@code room.error.wired.}. */
    public static final String NOT_CONTROLLED_ERROR = "camera_not_controlled";

    public static final String SPEECH_LIMIT_ERROR = "cinematic_speech_limit";
    /** The text of the custom event a skip raises (trigger wf_trg_cine_skip_camera). */
    public static final String SKIP_EVENT_TEXT = "cinematic_skip_camera";
    /** A client's timer may run this much ahead of the server's. */
    static final long CLOCK_TOLERANCE_MS = 250;

    private static final Map<Integer, Map<Integer, WiredCinematicViewer>> ROOMS = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT_SPEECH_ID = new AtomicInteger();

    private WiredCinematic() {}

    /**
     * What a speech box shows and does when the bubble ends. The operand is read at that moment; null when its
     * variable has no value then.
     */
    public record Speech(
            int autoCloseMs,
            boolean reveal,
            int nextAfterMs,
            boolean rightSide,
            String text,
            int reasonMask,
            int operator,
            Supplier<Integer> operand,
            int variableId) {}

    // ----- state -----

    /** Whether WIRED controls the player's camera in the room. */
    public static boolean isControlled(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        return viewer != null && viewer.controlled();
    }

    /** Whether the control refuses the player's own walking (op 76 param 0 off). */
    public static boolean walkBlocked(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        return viewer != null && viewer.controlled() && viewer.control(WiredCinematicViewer.WALK) == 0;
    }

    /** Whether the control refuses the player's chat (the chat bar stays only with params 7 and 1 on). */
    public static boolean chatBlocked(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        return viewer != null
                && viewer.controlled()
                && (viewer.control(WiredCinematicViewer.ROOM_BUBBLES) == 0
                        || viewer.control(WiredCinematicViewer.CHAT) == 0);
    }

    /** Whether the control refuses using furni (op 76 param 5 off). */
    public static boolean interactionBlocked(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        return viewer != null && viewer.controlled() && viewer.control(WiredCinematicViewer.INTERACT) == 0;
    }

    /** The player's open speech bubbles in the room. */
    public static int openSpeeches(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        return viewer == null ? 0 : viewer.openSpeeches();
    }

    // ----- what the boxes do -----

    /** Op 76: takes (or updates) the control of the player's camera with the ten params. */
    public static void control(Room room, User user, int[] params) {
        WiredCinematicViewer viewer = viewer(room, user, true);
        if (viewer == null) return;
        viewer.takeControl(params);
        RoomUnit unit = user.getRoomUnit();
        if (unit != null) unit.getCacheable().put(CAMERA_CONTROLLED_KEY, true);
        send(room, user, List.of(WiredCinematicOperation.control(params)));
    }

    /**
     * Op 70: gives the camera back (sent also without control, as its effects part works anyway); every bubble closes
     * as closed by wired.
     */
    public static void stop(Room room, User user, int durationMs, boolean stopEffects) {
        if (room == null || user == null || user.getUserInfo() == null) return;
        release(room, user, viewer(room, user, false), stopEffects, WiredCinematicSpeech.REASON_CLOSED);
        send(room, user, List.of(WiredCinematicOperation.stop(durationMs, stopEffects)));
    }

    /**
     * Shake, move, follow or zoom: sent while the player's camera is controlled; otherwise skipped and reported.
     *
     * @return whether it was sent
     */
    public static boolean sendControlled(Room room, User user, WiredCinematicOperation operation) {
        if (!requireControl(room, user)) return false;
        send(room, user, List.of(operation));
        return true;
    }

    /**
     * Op 75: a camera effect. Dizziness, flash and blur need the control (else skipped and reported).
     *
     * @return whether it was sent
     */
    public static boolean fx(Room room, User user, int type, int durationMs, int strength, boolean shake) {
        if (WiredCinematicViewer.FX_NEEDING_CONTROL.contains(type) && !requireControl(room, user)) return false;
        WiredCinematicViewer viewer = viewer(room, user, true);
        if (viewer == null) return false;
        viewer.fx(type, strength);
        send(room, user, List.of(WiredCinematicOperation.fx(type, durationMs, strength, shake)));
        return true;
    }

    /** Op 79: darkness on (action 0) or off; needs no control. */
    public static void darkness(Room room, User user, WiredCinematicOperation operation) {
        WiredCinematicViewer viewer = viewer(room, user, true);
        if (viewer == null) return;
        viewer.darkness(operation.params()[0] == 0);
        send(room, user, List.of(operation));
    }

    /**
     * Op 80 per speaker: a bubble for each, replacing the speaker's open bubble (which ends as replaced). A player
     * without control gets none; past {@link WiredCinematicViewer#MAX_OPEN_SPEECHES} open bubbles the rest are
     * refused. Both are reported.
     *
     * @return the bubbles opened
     */
    public static int speak(Room room, User user, List<WiredCinematicTarget> speakers, Speech speech) {
        if (speakers.isEmpty() || !requireControl(room, user)) return 0;
        WiredCinematicViewer viewer = viewer(room, user, true);
        if (viewer == null) return 0;
        List<WiredCinematicOperation> operations = new ArrayList<>();
        boolean limited = false;
        for (WiredCinematicTarget speaker : speakers) {
            int speechId = nextSpeechId();
            WiredCinematicSpeech bubble = new WiredCinematicSpeech(
                    speechId,
                    speaker.category(),
                    speaker.id(),
                    speech.reasonMask(),
                    speech.operator(),
                    speech.operand(),
                    speech.variableId(),
                    speech.autoCloseMs(),
                    speech.nextAfterMs(),
                    now());
            WiredCinematicViewer.Opened opened = viewer.open(bubble);
            if (opened.refused()) {
                limited = true;
                continue;
            }
            if (opened.replaced() != null) {
                applyCompletion(room, userId(user), opened.replaced(), WiredCinematicSpeech.REASON_REPLACED);
            }
            operations.add(WiredCinematicOperation.speech(
                    speaker,
                    speech.autoCloseMs(),
                    speech.reveal(),
                    speech.nextAfterMs(),
                    speechId,
                    speech.rightSide(),
                    speech.text()));
        }
        if (limited) WiredRuntimeErrors.send(room, SPEECH_LIMIT_ERROR);
        if (!operations.isEmpty()) send(room, user, operations);
        return operations.size();
    }

    /**
     * Op 86 per speaker: closes the speakers' bubbles, which end as closed by wired.
     *
     * @return whether it was sent
     */
    public static boolean closeSpeech(Room room, User user, List<WiredCinematicTarget> speakers) {
        if (speakers.isEmpty() || !requireControl(room, user)) return false;
        WiredCinematicViewer viewer = viewer(room, user, false);
        List<WiredCinematicOperation> operations = new ArrayList<>();
        for (WiredCinematicTarget speaker : speakers) {
            if (viewer != null) {
                for (WiredCinematicSpeech closed : viewer.closeSpeaker(speaker.category(), speaker.id())) {
                    applyCompletion(room, userId(user), closed, WiredCinematicSpeech.REASON_CLOSED);
                }
            }
            operations.add(WiredCinematicOperation.closeSpeech(speaker.category(), speaker.id()));
        }
        send(room, user, operations);
        return true;
    }

    // ----- what the client sends -----

    /**
     * 1992: the bubble ended in the client (0 next, 1 timeout, 2 cancel). Unknown ids, other rooms, repeats, and a
     * next or timeout the bubble does not offer or whose time has not come are ignored. A cancel whose speaker is
     * still in the room closes the bubble without changing the variable.
     *
     * @return whether a bubble ended
     */
    public static boolean speechCompleted(Room room, User user, int roomId, int speechId, int result) {
        return speechCompleted(room, user, roomId, speechId, result, now());
    }

    static boolean speechCompleted(Room room, User user, int roomId, int speechId, int result, long now) {
        if (room == null || room.getId() != roomId) return false;
        int reason = WiredCinematicSpeech.reasonOfResult(result);
        WiredCinematicViewer viewer = viewer(room, user, false);
        if (reason == 0 || viewer == null) return false;
        WiredCinematicSpeech speech = viewer.complete(speechId, reason, now + CLOCK_TOLERANCE_MS);
        if (speech == null) return false;
        if (reason == WiredCinematicSpeech.REASON_SPEAKER_LEFT && speakerPresent(room, speech)) return true;
        applyCompletion(room, userId(user), speech, reason);
        return true;
    }

    /**
     * 628: a skip. Accepted from a controlled player whose control allows skipping, or who may change the room's wired
     * and is not in playtest: the camera goes back (op 70) in the time the control box set, the bubbles close without
     * changing variables, then the skip triggers fire with the player.
     *
     * @return whether it was accepted
     */
    public static boolean skip(Room room, User user) {
        WiredCinematicViewer viewer = viewer(room, user, false);
        if (viewer == null || !viewer.controlled()) return false;
        boolean allowed = viewer.control(WiredCinematicViewer.SKIP) != 0
                || (room.canModifyWired(user) && !RoomPlayTestSupport.isPlayTestMode(user));
        if (!allowed) return false;
        int zoomBackMs = viewer.control(WiredCinematicViewer.ZOOM_BACK_MS);
        release(room, user, viewer, false, 0);
        send(room, user, List.of(WiredCinematicOperation.stop(zoomBackMs, false)));
        RoomUnit unit = user.getRoomUnit();
        if (unit != null) {
            WiredManager.handleEvent(WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                    .actor(unit)
                    .text(SKIP_EVENT_TEXT)
                    .build());
        }
        return true;
    }

    /** Whether the event is a skip of the camera control. */
    public static boolean isSkipEvent(WiredEvent event) {
        return event != null
                && event.getType() == WiredEvent.Type.CUSTOM
                && SKIP_EVENT_TEXT.equals(event.getText().orElse(null));
    }

    // ----- lifecycle -----

    /**
     * The player left the room or disconnected: their state goes (the client dropped it with the room) and the
     * bubbles they spoke in other players' views end as "speaker left".
     */
    public static void userLeft(Room room, User user) {
        if (room == null || user == null || user.getUserInfo() == null) return;
        Map<Integer, WiredCinematicViewer> viewers = ROOMS.get(room.getId());
        RoomUnit unit = user.getRoomUnit();
        if (unit != null) unit.getCacheable().remove(CAMERA_CONTROLLED_KEY);
        if (viewers == null) return;
        viewers.remove(userId(user));
        if (unit != null) {
            for (Map.Entry<Integer, WiredCinematicViewer> entry : viewers.entrySet()) {
                for (WiredCinematicSpeech closed :
                        entry.getValue().closeSpeaker(WiredCinematicOperation.CATEGORY_UNIT, unit.getId())) {
                    applyCompletion(room, entry.getKey(), closed, WiredCinematicSpeech.REASON_SPEAKER_LEFT);
                }
            }
        }
        if (viewers.isEmpty()) ROOMS.remove(room.getId(), viewers);
    }

    /** The room unloaded. */
    public static void drop(Room room) {
        if (room != null) ROOMS.remove(room.getId());
    }

    // ----- helpers -----

    /** Applies the bubble's variable operation to the viewer's user variable when the reason is in its mask. */
    static boolean applyCompletion(Room room, int userId, WiredCinematicSpeech speech, int reason) {
        if (room == null || speech == null || !speech.appliesOn(reason)) return false;
        int holder = UserVariableHolders.ofUser(userId);
        RoomUserVariableManager variables = room.getUserVariableManager();
        if (holder == 0 || variables == null) return false;
        WiredVariableDefinitionInfo definition = variables.getDefinitionInfo(speech.variableId());
        if (definition == null || !definition.hasValue() || definition.isReadOnly()) return false;
        Integer operand = speech.operand() == null ? null : speech.operand().get();
        if (operand == null && !WiredVariableOperations.isUnary(speech.operator())) return false;
        int current = variables.getCurrentValue(holder, speech.variableId());
        int next = WiredVariableOperations.applyNormalized(speech.operator(), current, operand);
        return variables.updateVariableValue(holder, speech.variableId(), next);
    }

    private static void release(
            Room room, User user, WiredCinematicViewer viewer, boolean stopEffects, int speechReason) {
        RoomUnit unit = user.getRoomUnit();
        if (unit != null) unit.getCacheable().remove(CAMERA_CONTROLLED_KEY);
        if (viewer == null) return;
        for (WiredCinematicSpeech closed : viewer.release(stopEffects)) {
            applyCompletion(room, userId(user), closed, speechReason);
        }
        Map<Integer, WiredCinematicViewer> viewers = ROOMS.get(room.getId());
        if (viewers != null && viewer.idle()) viewers.remove(userId(user), viewer);
    }

    /** Whether WIRED controls the player's camera; false is reported to the room. */
    public static boolean requireControl(Room room, User user) {
        if (room == null || user == null) return false;
        if (isControlled(room, user)) return true;
        WiredRuntimeErrors.send(room, NOT_CONTROLLED_ERROR);
        return false;
    }

    private static WiredCinematicViewer viewer(Room room, User user, boolean create) {
        if (room == null || user == null || user.getUserInfo() == null) return null;
        int userId = userId(user);
        if (!create) {
            Map<Integer, WiredCinematicViewer> viewers = ROOMS.get(room.getId());
            return viewers == null ? null : viewers.get(userId);
        }
        return ROOMS.computeIfAbsent(room.getId(), _ -> new ConcurrentHashMap<>())
                .computeIfAbsent(userId, _ -> new WiredCinematicViewer());
    }

    /** Whether the bubble's speaker is still in the room. */
    private static boolean speakerPresent(Room room, WiredCinematicSpeech speech) {
        if (speech.category() != WiredCinematicOperation.CATEGORY_UNIT) {
            return room.getUserItem(BuildersClubItemIds.fromWire(room, speech.speakerId())) != null;
        }
        return room.getRoomUnits() != null
                && room.getRoomUnits().stream().anyMatch(unit -> unit.getId() == speech.speakerId());
    }

    private static long now() {
        return System.nanoTime() / 1_000_000L;
    }

    private static int userId(User user) {
        return user.getUserInfo().getId();
    }

    private static int nextSpeechId() {
        return NEXT_SPEECH_ID.updateAndGet(id -> id >= Integer.MAX_VALUE - 1 ? 1 : id + 1);
    }

    private static void send(Room room, User user, List<WiredCinematicOperation> operations) {
        if (user.getClient() != null) {
            user.getClient().sendResponse(new CinematicOperationsComposer(room.getId(), operations));
        }
    }

    /** Forgets every room (tests). */
    static void clear() {
        ROOMS.clear();
    }
}
