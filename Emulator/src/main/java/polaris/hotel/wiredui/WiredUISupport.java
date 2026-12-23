package polaris.hotel.wiredui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.interactions.InteractionWiredTrigger;
import polaris.hotel.items.interactions.wiredui.InteractionWiredUI;
import polaris.hotel.items.interactions.wiredui.WiredTriggerUIInput;
import polaris.hotel.modtool.WordFilter;
import polaris.hotel.rooms.BuildersClubItemIds;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomWiredDisableSupport;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.hotel.wired.core.WiredEvent;
import polaris.hotel.wired.core.WiredManager;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.generic.alerts.BubbleAlertComposer;
import polaris.messages.outgoing.wired.WiredEnvironmentComposer;
import polaris.messages.outgoing.wiredui.WiredUICloseComposer;
import polaris.messages.outgoing.wiredui.WiredUIConfigurationComposer;
import polaris.messages.outgoing.wiredui.WiredUIInputResultComposer;
import polaris.messages.outgoing.wiredui.WiredUIShowComposer;
import polaris.messages.outgoing.wiredui.WiredUIUpdateResultComposer;

/**
 * The server side of the official Wired UI: the configuration of the {@code wf_ui_*} furni, the windows each player
 * has open (one window per window group, which the client leaves to the server), the inputs players send and the
 * events they fire for wf_trg_ui_input / wf_trg_ui_closed, and the room's wired environment flags.
 *
 * <p>Window state is per room and per player, kept in memory: it goes when the player leaves, when the furni is
 * picked up (the player gets a close) and when the room unloads.
 */
public final class WiredUISupport {
    /** wf_trg_ui_* and the boxes that work on windows refuse picks that are not Wired UI furni (or none). */
    public static final String REQUIRE_UI_FURNITURE = "wiredfurni.error.require_ui_furniture";
    /** wf_trg_ui_input refuses a list that is not 1 to 10 distinct, well shaped input identifiers. */
    public static final String INPUTS_INVALID = "wiredfurni.error.ui.inputs_invalid";

    /** The text of a ui_closed event; never an input identifier, so the two triggers cannot mix them up. */
    public static final String CLOSED_EVENT_TEXT = "ui_closed";

    /** Input result: accepted. */
    static final int RESULT_ACCEPTED = 0;
    /** Input result: the window is not open for the player, or it has no such input. */
    static final int RESULT_REFUSED = 1;

    private static final ConcurrentHashMap<Integer, WiredUIWindows> ROOMS = new ConcurrentHashMap<>();

    private WiredUISupport() {}

    // ==================== Configuration ====================

    /** 9487: the stored window of a Wired UI furni, for a player who may open wired editors here. */
    public static void sendConfiguration(Room room, User user, int furniId) {
        if (room == null || user == null || !room.canInspectWired(user)) return;
        if (!(room.getUserItem(furniId) instanceof InteractionWiredUI furni)) return;
        send(user, new WiredUIConfigurationComposer(furni.configuration().current(furni.getId()), furni.getId()));
    }

    /** Tells the builder the word filter changed a text; the client has its words ({@code notification.<key>.*}). */
    static final String MESSAGE_BLOCKED = "content_moderation.message_blocked";

    /** 2196: validates and stores a window, and answers 3596 with the result. Returns the result code. */
    public static int updateConfiguration(Room room, User user, WiredUIData sent) {
        if (room == null || user == null || sent == null) return WiredUIValidator.FURNI_GONE;
        // The window was read as the client sent it; its furni id is translated here.
        int itemId = BuildersClubItemIds.fromWire(room, sent.furniId());
        int code = updateResult(room, user, sent, itemId);
        send(user, new WiredUIUpdateResultComposer(itemId, code));
        return code;
    }

    private static int updateResult(Room room, User user, WiredUIData sent, int itemId) {
        UserItem item = room.getUserItem(itemId);
        if (!(item instanceof InteractionWiredUI furni)) return WiredUIValidator.FURNI_GONE;
        if (!room.canModifyWired(user)) return WiredUIValidator.NO_PERMISSION;
        if (RoomWiredDisableSupport.isWiredDisabled(room)) return WiredUIValidator.WIRED_DISABLED;

        WiredUIConfiguration configuration = furni.configuration();
        int code = WiredUIValidator.validate(
                sent, configuration.type(), identifier -> cutsceneIdentifierTaken(room, furni.getId(), identifier));
        if (code == WiredUIValidator.OK) {
            boolean[] filtered = {false};
            UnaryOperator<String> filter = wordFilter();
            WiredUIData kept = sent.withFilteredTexts(text -> {
                String clean = filter.apply(text);
                if (clean != null && !clean.equals(text)) filtered[0] = true;
                return clean;
            });
            configuration.replace(kept, furni.getId(), !furni.isTemporary());
            if (filtered[0]) send(user, new BubbleAlertComposer(MESSAGE_BLOCKED, Map.of("context", "WIRED_CHAT")));
        }
        return code;
    }

    /**
     * The hotel word filter, as wired texts go through it: without a user, so a filtered word in a saved window
     * never mutes the builder. Unchanged text when the filter is not running.
     */
    private static UnaryOperator<String> wordFilter() {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        WordFilter filter = environment == null ? null : environment.getWordFilter();
        if (filter == null) return text -> text;
        return text -> filter.filter(text, null);
    }

    /** Whether another cutscene window in the room already answers to {@code identifier}. */
    static boolean cutsceneIdentifierTaken(Room room, int itemId, String identifier) {
        for (InteractionWiredUI other : uiFurni(room)) {
            if (other.getId() == itemId || other.configuration().type() != WiredUIType.CUTSCENE) continue;
            if (identifier.equals(other.configuration().current(other.getId()).identifier())) return true;
        }
        return false;
    }

    // ==================== Inputs ====================

    /** 1372: an input of a player's window. */
    public static void handleInput(Room room, User user, int furniId, int requestId, String inputName, String value) {
        handleInput(room, user, furniId, requestId, inputName, value, System.currentTimeMillis());
    }

    static void handleInput(
            Room room, User user, int furniId, int requestId, String inputName, String value, long nowMs) {
        if (room == null || user == null || user.getUserInfo() == null) return;
        String name = inputName == null ? "" : inputName;
        String echoed = value == null ? "" : value;
        int userId = user.getUserInfo().getId();
        WiredUIWindows windows = windows(room);
        InteractionWiredUI furni = room.getUserItem(furniId) instanceof InteractionWiredUI window ? window : null;
        // The window as the player was shown it: its inputs are the ones the player sees.
        WiredUIData shown = furni == null ? null : windows.shown(userId, furni.getId());

        // Every input counts towards the limit but the one that ends an open dialog or cutscene, which a window
        // takes once per show; over the limit nothing is answered.
        boolean ending = shown != null && shown.type() != WiredUIType.KEYBOARD && WiredUIInputs.accepts(shown, name);
        if (!ending && !windows.tryInput(userId, nowMs)) return;

        if (shown == null) {
            // Keys never wait for an answer, so a stray key of a keyboard that is not open is dropped.
            if (furni != null && furni.configuration().type() == WiredUIType.KEYBOARD) return;
            send(user, new WiredUIInputResultComposer(furniId, requestId, name, RESULT_REFUSED, echoed));
            return;
        }

        if (shown.type() == WiredUIType.KEYBOARD) {
            // Keys never wait for an answer and never close the window; unknown keys are dropped.
            if (WiredUIInputs.accepts(shown, name)) fireInput(room, user, furni, WiredUIInputs.identifier(shown, name));
            return;
        }

        // Closed here before anything fires, so a repeated click cannot end the same window twice.
        if (!ending || !windows.closeOne(userId, furni.getId())) {
            send(user, new WiredUIInputResultComposer(furniId, requestId, name, RESULT_REFUSED, echoed));
            return;
        }

        send(user, new WiredUIInputResultComposer(furniId, requestId, name, RESULT_ACCEPTED, echoed));
        endWindow(room, user, furni, shown, name);
    }

    /** 727: the player closed a dialog; the same as its input {@code close}, without an answer. */
    public static void handleClose(Room room, User user, int furniId) {
        if (room == null || user == null || user.getUserInfo() == null) return;
        UserItem item = room.getUserItem(furniId);
        WiredUIWindows windows = ROOMS.get(room.getId());
        if (!(item instanceof InteractionWiredUI furni) || windows == null) return;

        int userId = user.getUserInfo().getId();
        WiredUIData shown = windows.shown(userId, furni.getId());
        if (shown == null || !WiredUIType.isDialog(shown.type())) return;
        if (!windows.closeOne(userId, furni.getId())) return;
        endWindow(room, user, furni, shown, WiredUIInputs.CLOSE);
    }

    /**
     * The player ended a window (already closed here) with {@code name}: the client is told to hide it when it waits
     * for the server (a listened input), then ui_input fires and after it ui_closed.
     */
    private static void endWindow(Room room, User user, InteractionWiredUI furni, WiredUIData data, String name) {
        String identifier = WiredUIInputs.identifier(data, name);
        if (listenedInputs(room).contains(identifier)) {
            send(user, new WiredUICloseComposer(furni.getId()));
        }
        fireInput(room, user, furni, identifier);
        fireClosed(room, user, furni);
    }

    private static void fireInput(Room room, User user, InteractionWiredUI furni, String identifier) {
        fire(room, user, furni, identifier);
    }

    private static void fireClosed(Room room, User user, InteractionWiredUI furni) {
        fire(room, user, furni, CLOSED_EVENT_TEXT);
    }

    private static void fire(Room room, User user, InteractionWiredUI furni, String text) {
        if (user.getRoomUnit() == null) return;
        WiredManager.handleEvent(WiredEvent.builder(WiredEvent.Type.CUSTOM, room)
                .actor(user.getRoomUnit())
                .sourceItem(furni)
                .text(text)
                .build());
    }

    /** Whether {@code event} is a ui_input of furni {@code picks} for one of {@code identifiers}. */
    public static boolean isInputEvent(WiredEvent event, Collection<Integer> picks, Collection<String> identifiers) {
        String text = eventText(event, picks);
        return text != null && !text.equals(CLOSED_EVENT_TEXT) && identifiers.contains(text);
    }

    /** Whether {@code event} is a player closing the window of one of the furni {@code picks}. */
    public static boolean isClosedEvent(WiredEvent event, Collection<Integer> picks) {
        return CLOSED_EVENT_TEXT.equals(eventText(event, picks));
    }

    private static String eventText(WiredEvent event, Collection<Integer> picks) {
        if (event == null || picks == null || event.getType() != WiredEvent.Type.CUSTOM) return null;
        UserItem source = event.getSourceItem().orElse(null);
        if (!(source instanceof InteractionWiredUI) || !picks.contains(source.getId())) return null;
        return event.getText().orElse(null);
    }

    // ==================== Wired boxes ====================

    /**
     * wf_act_open_ui: shows each furni's window to each user. A window of the same furni or of the same non-empty
     * group that is already open is closed first with {@code closeExisting}; otherwise that window is not opened. One
     * run shows at most one window of a group (the first picked), and never a cutscene that has nothing to answer.
     */
    public static void openWindows(
            Room room, Collection<User> users, List<InteractionWiredUI> furni, boolean closeExisting) {
        if (room == null || users == null || furni == null || furni.isEmpty()) return;
        List<WiredUIData> shownData = new ArrayList<>();
        for (InteractionWiredUI window : furni) {
            WiredUIData data = window.configuration().current(window.getId());
            if (canShow(data)) shownData.add(data);
        }
        if (shownData.isEmpty()) return;
        WiredUIWindows windows = windows(room);
        for (User user : users) {
            if (user == null || user.getUserInfo() == null) continue;
            int userId = user.getUserInfo().getId();
            Set<String> shownGroups = new HashSet<>();
            for (WiredUIData data : shownData) {
                String group = data.windowGroup();
                if (!group.isEmpty() && shownGroups.contains(group)) continue;
                WiredUIWindows.OpenResult result = windows.open(userId, data, closeExisting);
                if (!result.shown()) continue;
                if (!group.isEmpty()) shownGroups.add(group);
                for (int closed : result.closed()) {
                    send(user, new WiredUICloseComposer(closed));
                }
                send(user, new WiredUIShowComposer(data, data.furniId()));
            }
        }
    }

    /** A cutscene without an identifier or without options cannot be answered, so it is never shown. */
    private static boolean canShow(WiredUIData data) {
        return data.type() != WiredUIType.CUTSCENE || (!data.identifier().isEmpty() && !data.options.isEmpty());
    }

    /**
     * wf_act_close_ui: closes each furni's window for each user and, with {@code closeGroup}, every window sharing a
     * non-empty group with one of them (the group of the user's open window of that furni, else its stored group). A
     * close by wired does not fire wf_trg_ui_closed.
     */
    public static void closeWindows(
            Room room, Collection<User> users, List<InteractionWiredUI> furni, boolean closeGroup) {
        if (room == null || users == null || furni == null || furni.isEmpty()) return;
        WiredUIWindows windows = ROOMS.get(room.getId());
        if (windows == null) return;
        Map<Integer, String> picks = new LinkedHashMap<>();
        for (InteractionWiredUI window : furni) {
            picks.put(
                    window.getId(),
                    window.configuration().current(window.getId()).windowGroup());
        }
        for (User user : users) {
            if (user == null || user.getUserInfo() == null) continue;
            for (int closed : windows.close(user.getUserInfo().getId(), picks, closeGroup)) {
                send(user, new WiredUICloseComposer(closed));
            }
        }
    }

    /** wf_cnd_ui_is_open: whether the user has one of the furni's windows open (with {@code matchGroup}, its group). */
    public static boolean isOpen(Room room, User user, List<InteractionWiredUI> furni, boolean matchGroup) {
        if (room == null || user == null || user.getUserInfo() == null || furni == null || furni.isEmpty()) {
            return false;
        }
        WiredUIWindows windows = ROOMS.get(room.getId());
        return windows != null && windows.isAnyOpen(user.getUserInfo().getId(), ids(furni), groups(furni), matchGroup);
    }

    /** The picked furni that are Wired UI furni in the room, in pick order. */
    public static List<InteractionWiredUI> pickedWindows(Room room, Collection<Integer> picks) {
        List<InteractionWiredUI> windows = new ArrayList<>();
        if (room == null || picks == null) return windows;
        for (Integer id : picks) {
            if (id != null && room.getUserItem(id) instanceof InteractionWiredUI window) windows.add(window);
        }
        return windows;
    }

    /**
     * The checks every Wired UI box applies to its picks on save: at least one, and every picked furni (that still
     * exists) a Wired UI furni. Returns the refusal key, or {@code null}.
     */
    public static String pickRefusal(Room room, int[] furniIds) {
        if (furniIds == null || furniIds.length == 0) return REQUIRE_UI_FURNITURE;
        if (room == null) return null;
        for (int id : furniIds) {
            UserItem item = room.getUserItem(id);
            if (item != null && !(item instanceof InteractionWiredUI)) return REQUIRE_UI_FURNITURE;
        }
        return null;
    }

    private static Set<Integer> ids(List<InteractionWiredUI> furni) {
        Set<Integer> ids = new LinkedHashSet<>();
        for (InteractionWiredUI window : furni) ids.add(window.getId());
        return ids;
    }

    private static Set<String> groups(List<InteractionWiredUI> furni) {
        Set<String> groups = new LinkedHashSet<>();
        for (InteractionWiredUI window : furni) {
            String group = window.configuration().current(window.getId()).windowGroup();
            if (group != null && !group.isEmpty()) groups.add(group);
        }
        return groups;
    }

    // ==================== Environment ====================

    /** The union of the identifiers every wf_trg_ui_input in the room listens for (environment packet). */
    public static List<String> listenedInputs(Room room) {
        Set<String> listened = new LinkedHashSet<>();
        if (room == null || room.getRoomSpecialTypes() == null) return new ArrayList<>(listened);
        for (InteractionWiredTrigger trigger : room.getRoomSpecialTypes().getTriggers()) {
            if (trigger instanceof WiredTriggerUIInput input) listened.addAll(input.getInputs());
        }
        return new ArrayList<>(listened);
    }

    /** Whether the room has a Wired UI furni, which makes the client warn players about custom input windows. */
    public static boolean hasCustomInputUI(Room room) {
        return !uiFurni(room).isEmpty();
    }

    /** The input identifiers the wf_trg_ui_input editor offers: those of every Wired UI furni in the room. */
    public static List<String> inputOptions(Room room) {
        Set<String> options = new LinkedHashSet<>();
        List<InteractionWiredUI> furni = uiFurni(room);
        furni.sort(Comparator.comparingInt(UserItem::getId));
        for (InteractionWiredUI window : furni) {
            options.addAll(WiredUIInputs.identifiers(window.configuration().current(window.getId())));
        }
        return new ArrayList<>(options);
    }

    /**
     * Wired context entry 10 of a trigger definition: the room's input options followed by the identifiers the box
     * already holds that no furni offers any more. {@code null} for any other box.
     */
    public static List<String> triggerInputOptions(Object box) {
        if (!(box instanceof WiredTriggerUIInput trigger)) return null;
        Set<String> options = new LinkedHashSet<>(inputOptions(roomOf(trigger)));
        options.addAll(trigger.getInputs());
        return new ArrayList<>(options);
    }

    private static Room roomOf(UserItem item) {
        if (item == null || item.getRoomId() <= 0) return null;
        if (WiredPlatform.gameEnvironment() == null
                || WiredPlatform.gameEnvironment().getRoomManager() == null) {
            return null;
        }
        return WiredPlatform.gameEnvironment().getRoomManager().getRoom(item.getRoomId());
    }

    private static List<InteractionWiredUI> uiFurni(Room room) {
        List<InteractionWiredUI> furni = new ArrayList<>();
        if (room == null) return furni;
        Collection<UserItem> items = room.getFloorItems();
        if (items == null) return furni;
        for (UserItem item : items) {
            if (item instanceof InteractionWiredUI window) furni.add(window);
        }
        return furni;
    }

    /** Sends the room's wired environment again, so its players get the new flags. */
    public static void refreshEnvironment(Room room) {
        if (room == null || !room.isLoaded() || room.getUserCount() <= 0) return;
        room.sendComposer(new WiredEnvironmentComposer(room).compose());
    }

    // ==================== Room lifecycle ====================

    /** A furni was placed: a Wired UI furni or an input trigger can change the environment flags. */
    public static void itemAdded(Room room, UserItem item) {
        if (item instanceof InteractionWiredUI || item instanceof WiredTriggerUIInput) refreshEnvironment(room);
    }

    /** A furni left the room: its open windows close (the players get a close) and the flags may change. */
    public static void itemRemoved(Room room, UserItem item) {
        if (room == null) return;
        if (item instanceof InteractionWiredUI furni) {
            WiredUIWindows windows = ROOMS.get(room.getId());
            if (windows != null) {
                for (int userId : windows.forgetFurni(furni.getId())) {
                    send(room.getUser(userId), new WiredUICloseComposer(furni.getId()));
                }
            }
            refreshEnvironment(room);
        } else if (item instanceof WiredTriggerUIInput) {
            refreshEnvironment(room);
        }
    }

    /** The player left the room; the client threw its windows away. */
    public static void userLeft(Room room, int userId) {
        if (room == null) return;
        WiredUIWindows windows = ROOMS.get(room.getId());
        if (windows == null) return;
        windows.forgetUser(userId);
    }

    /** The room unloaded. */
    public static void drop(Room room) {
        if (room != null) ROOMS.remove(room.getId());
    }

    /** The window state of the room, made on first use; it stays until the room unloads. */
    static WiredUIWindows windows(Room room) {
        return ROOMS.computeIfAbsent(room.getId(), _ -> new WiredUIWindows());
    }

    private static void send(User user, MessageComposer composer) {
        if (user == null) return;
        GameClient client = user.getClient();
        if (client != null) client.sendResponse(composer);
    }
}
