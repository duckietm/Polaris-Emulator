package polaris.hotel.wiredui;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Wired UI windows each player of one room has open: per user, a copy of each open window as it was when it was
 * shown, so its inputs and its group stay those the player sees even when the furni is configured again. The client
 * keeps no group rules, so the server enforces "one window per group" here. Also holds the input allowance per user.
 */
final class WiredUIWindows {
    /** Inputs a user may send in one window of {@link #INPUT_WINDOW_MS}; the rest are dropped without an answer. */
    static final int INPUTS_PER_WINDOW = 20;

    static final long INPUT_WINDOW_MS = 1_000L;

    private final Map<Integer, LinkedHashMap<Integer, WiredUIData>> open = new HashMap<>();
    private final Map<Integer, long[]> inputAllowance = new HashMap<>();

    /** What opening a window did: whether it is shown, and the windows it closed to make room. */
    record OpenResult(boolean shown, List<Integer> closed) {}

    /**
     * Opens {@code window} (its furni id set) for the user. When the same furni, or a window of the same non-empty
     * group, is already open, {@code closeExisting} closes those first; otherwise nothing is opened.
     */
    synchronized OpenResult open(int userId, WiredUIData window, boolean closeExisting) {
        int furniId = window.furniId();
        String group = window.windowGroup();
        LinkedHashMap<Integer, WiredUIData> windows = this.open.computeIfAbsent(userId, _ -> new LinkedHashMap<>());
        List<Integer> conflicts = new ArrayList<>();
        for (Map.Entry<Integer, WiredUIData> entry : windows.entrySet()) {
            if (entry.getKey() == furniId || sameGroup(group, entry.getValue().windowGroup())) {
                conflicts.add(entry.getKey());
            }
        }
        if (!conflicts.isEmpty() && !closeExisting) {
            return new OpenResult(false, List.of());
        }
        conflicts.forEach(windows::remove);
        windows.put(furniId, window.copy());
        return new OpenResult(true, List.copyOf(conflicts));
    }

    /**
     * Closes the user's windows of the picked furni and, with {@code closeGroup}, every window sharing a non-empty
     * group with one of them: the group of the open copy when the user has that furni's window open, else its stored
     * group ({@code storedGroups}, by furni id). Returns the furni whose windows closed.
     */
    synchronized List<Integer> close(int userId, Map<Integer, String> storedGroups, boolean closeGroup) {
        LinkedHashMap<Integer, WiredUIData> windows = this.open.get(userId);
        if (windows == null) return List.of();
        Set<String> groups = new HashSet<>();
        if (closeGroup) {
            for (Map.Entry<Integer, String> pick : storedGroups.entrySet()) {
                WiredUIData shown = windows.get(pick.getKey());
                String group = shown != null ? shown.windowGroup() : pick.getValue();
                if (group != null && !group.isEmpty()) groups.add(group);
            }
        }
        List<Integer> closed = new ArrayList<>();
        Iterator<Map.Entry<Integer, WiredUIData>> iterator = windows.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, WiredUIData> window = iterator.next();
            if (storedGroups.containsKey(window.getKey())
                    || inGroups(window.getValue().windowGroup(), groups)) {
                closed.add(window.getKey());
                iterator.remove();
            }
        }
        if (windows.isEmpty()) this.open.remove(userId);
        return closed;
    }

    /** Closes one window, as the user did; false when it was not open. */
    synchronized boolean closeOne(int userId, int furniId) {
        LinkedHashMap<Integer, WiredUIData> windows = this.open.get(userId);
        if (windows == null || windows.remove(furniId) == null) return false;
        if (windows.isEmpty()) this.open.remove(userId);
        return true;
    }

    synchronized boolean isOpen(int userId, int furniId) {
        return this.shown(userId, furniId) != null;
    }

    /** A copy of the user's open window of the furni as it was shown, or null when it is not open. */
    synchronized WiredUIData shown(int userId, int furniId) {
        LinkedHashMap<Integer, WiredUIData> windows = this.open.get(userId);
        WiredUIData window = windows == null ? null : windows.get(furniId);
        return window == null ? null : window.copy();
    }

    /** Whether the user has one of the furni's windows open, or with {@code matchGroup} one of their groups. */
    synchronized boolean isAnyOpen(int userId, Collection<Integer> furniIds, Set<String> groups, boolean matchGroup) {
        LinkedHashMap<Integer, WiredUIData> windows = this.open.get(userId);
        if (windows == null) return false;
        for (Map.Entry<Integer, WiredUIData> window : windows.entrySet()) {
            if (furniIds.contains(window.getKey())
                    || (matchGroup && inGroups(window.getValue().windowGroup(), groups))) {
                return true;
            }
        }
        return false;
    }

    /** The user left the room: the client threw every window away. */
    synchronized void forgetUser(int userId) {
        this.open.remove(userId);
        this.inputAllowance.remove(userId);
    }

    /** The furni left the room: the users whose window of it was open (now closed). */
    synchronized List<Integer> forgetFurni(int furniId) {
        List<Integer> users = new ArrayList<>();
        Iterator<Map.Entry<Integer, LinkedHashMap<Integer, WiredUIData>>> iterator =
                this.open.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<Integer, LinkedHashMap<Integer, WiredUIData>> entry = iterator.next();
            if (entry.getValue().remove(furniId) != null) users.add(entry.getKey());
            if (entry.getValue().isEmpty()) iterator.remove();
        }
        return users;
    }

    /** Whether one more input of the user fits in the current one-second window; counts it when it does. */
    synchronized boolean tryInput(int userId, long nowMs) {
        long[] allowance = this.inputAllowance.computeIfAbsent(userId, _ -> new long[] {nowMs, 0});
        if (nowMs - allowance[0] >= INPUT_WINDOW_MS) {
            allowance[0] = nowMs;
            allowance[1] = 0;
        }
        if (allowance[1] >= INPUTS_PER_WINDOW) return false;
        allowance[1]++;
        return true;
    }

    synchronized boolean isEmpty() {
        return this.open.isEmpty() && this.inputAllowance.isEmpty();
    }

    private static boolean sameGroup(String group, String other) {
        return group != null && !group.isEmpty() && group.equals(other);
    }

    private static boolean inGroups(String group, Set<String> groups) {
        return group != null && !group.isEmpty() && groups != null && groups.contains(group);
    }
}
