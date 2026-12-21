package polaris.hotel.wired.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import polaris.WiredPlatform;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.quests.RewardTrack;
import polaris.hotel.quests.RewardTrackManager;
import polaris.hotel.quests.UserRewardTrackState;
import polaris.hotel.rooms.Room;
import polaris.hotel.rooms.RoomUnit;
import polaris.hotel.users.User;
import polaris.threading.ThreadPooling;

/**
 * What the achievement and reward-track wired boxes do once they fire. Every gate is checked here,
 * again on the worker that does the work: the hotel switch and allow-list, the room's own
 * declaration, the user still being in the room, and the per-user allowance of the window.
 */
public final class WiredHotelProgress {
    /** Progress mode: raise the progress to the amount; below it, add the difference. */
    public static final int MODE_RAISE_TO = 0;

    /** Progress mode: add the amount. */
    public static final int MODE_ADD = 1;

    public static final int MAX_AMOUNT = 1_000_000;

    /**
     * AIR's Progress Achievement takes 0..int max ({@code createValueOrVariableSection(..., 0, int max)}); the hotel's
     * per-window allowance still bounds what a user is given.
     */
    public static final int MAX_ACHIEVEMENT_AMOUNT = Integer.MAX_VALUE;

    /** Reward track and task ids, as the staff editor stores them. */
    public static final int MAX_REWARD_TRACK_ID_LENGTH = 64;

    /** AIR's reward track id inputs on the wired boxes ({@code TextInputParam("", 100, ...)}). */
    public static final int MAX_WIRED_REWARD_TRACK_ID_LENGTH = 100;

    /** The track's allow-list entry for one of its tasks: {@code track:task}. */
    public static final char TASK_SEPARATOR = ':';

    /**
     * Hands the granted amount to the achievement system; the hotel's is
     * {@link polaris.hotel.achievements.AchievementManager}.
     */
    @FunctionalInterface
    public interface AchievementProgressor {
        void progress(User user, Achievement achievement, int amount);
    }

    private WiredHotelProgress() {}

    public static int normalizeMode(int mode) {
        return mode == MODE_RAISE_TO ? MODE_RAISE_TO : MODE_ADD;
    }

    public static int normalizeAmount(int amount) {
        return Math.clamp(amount, 1, MAX_AMOUNT);
    }

    /** A Progress Achievement amount: 0..{@link #MAX_ACHIEVEMENT_AMOUNT}, as AIR. 0 progresses nothing. */
    public static int normalizeAchievementAmount(int amount) {
        return Math.max(0, amount);
    }

    /** A reward track or task id as the staff editor accepts it (letters, digits, '_', '-', '.'), or empty. */
    public static String normalizeRewardTrackId(String value) {
        if (value == null) {
            return "";
        }
        String id = value.trim();
        if (id.isEmpty() || id.length() > MAX_REWARD_TRACK_ID_LENGTH) {
            return "";
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.')) {
                return "";
            }
        }
        return id;
    }

    /**
     * A Progress Reward Track id as AIR's box takes it: 1..100 of {@code [a-zA-Z0-9_]}, else empty. The staff
     * editor keeps its own rules ({@link #normalizeRewardTrackId}).
     */
    public static String normalizeProgressRewardTrackId(String value) {
        // Surrounding blanks are not part of any id (AIR's input cannot type them); they are dropped, not refused.
        String id = value == null ? "" : value.trim();
        if (id.isEmpty() || id.length() > MAX_WIRED_REWARD_TRACK_ID_LENGTH) {
            return "";
        }
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!((c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c == '_')) {
                return "";
            }
        }
        return id;
    }

    /**
     * A Reset Reward Track id as AIR's box takes it: anything but a tab, at most 100, and it may be empty (the box then
     * resets nothing). {@code null} when the text cannot be one.
     */
    public static String normalizeResetRewardTrackId(String value) {
        if (value == null) {
            return "";
        }
        if (value.length() > MAX_WIRED_REWARD_TRACK_ID_LENGTH || value.indexOf('\t') >= 0) {
            return null;
        }
        return value;
    }

    /**
     * A stored reward track box id: what the box takes now, or failing that what it took before (the staff editor's
     * characters, at most 64), so boxes saved under the older rules keep their track.
     */
    public static String loadWiredRewardTrackId(String value, boolean reset) {
        String current = reset ? normalizeResetRewardTrackId(value) : normalizeProgressRewardTrackId(value);
        if (current != null && !current.isEmpty()) {
            return current;
        }
        return normalizeRewardTrackId(value);
    }

    /** The users behind the units who are still in the room, at most {@link WiredHotelProgressPolicy#MAX_USERS_PER_FIRING}. */
    public static List<User> presentUsers(Room room, Collection<RoomUnit> units) {
        List<User> users = new ArrayList<>();
        if (room == null || units == null) {
            return users;
        }

        Set<Integer> seen = new LinkedHashSet<>();
        for (RoomUnit unit : units) {
            if (users.size() >= WiredHotelProgressPolicy.MAX_USERS_PER_FIRING) {
                break;
            }
            User user = unit == null ? null : room.getUser(unit);
            if (isPresent(user, room) && seen.add(user.getUserInfo().getId())) {
                users.add(user);
            }
        }

        return users;
    }

    public static boolean isPresent(User user, Room room) {
        return user != null
                && room != null
                && user.getUserInfo() != null
                && user.getUserInfo().getId() > 0
                && user.getUserInfo().getCurrentRoom() == room
                && user.getRoomUnit() != null
                && user.getRoomUnit().isInRoom();
    }

    /**
     * Progresses {@code achievement} for the users. Nothing happens unless the hotel allows it, the
     * room declares it with an achievement enabler, and the user is still in the room. Returns the
     * units handed out.
     */
    public static int progressAchievement(
            Room room,
            List<User> users,
            Achievement achievement,
            Set<String> declared,
            int mode,
            int amount,
            WiredHotelProgressPolicy policy,
            WiredProgressLimiter limiter,
            AchievementProgressor progressor) {
        if (achievement == null
                || policy == null
                || limiter == null
                || progressor == null
                || declared == null
                || !policy.allows(achievement.name)
                || !declared.contains(achievement.name)) {
            return 0;
        }

        int wanted = normalizeAchievementAmount(amount);
        int given = 0;
        for (User user : bounded(users)) {
            if (!isPresent(user, room)) {
                continue;
            }
            int requested = wanted;
            if (normalizeMode(mode) == MODE_RAISE_TO) {
                int current = user.getUserStats() == null
                        ? 0
                        : Math.max(0, user.getUserStats().getAchievementProgress(achievement));
                requested = wanted - current;
            }
            if (requested <= 0) {
                continue;
            }
            int granted = limiter.acquire(
                    user.getUserInfo().getId(),
                    "achievement:" + achievement.name,
                    requested,
                    policy.maxPerWindow(),
                    policy.windowMs());
            if (granted > 0) {
                progressor.progress(user, achievement, granted);
                given += granted;
            }
        }
        return given;
    }

    /** Whether the hotel lets wired move {@code task} of {@code trackId}: the whole track or that task is listed. */
    public static boolean allowsTask(WiredHotelProgressPolicy policy, String trackId, String taskId) {
        return policy != null
                && trackId != null
                && taskId != null
                && (policy.allows(trackId) || policy.allows(trackId + TASK_SEPARATOR + taskId));
    }

    /**
     * Moves a reward-track task for the users: {@code add} adds the amount, otherwise the progress
     * becomes the amount. Every unit above the current progress counts against the allowance.
     * Returns the units handed out.
     */
    public static int progressRewardTrack(
            Room room,
            List<User> users,
            RewardTrackManager manager,
            String trackId,
            String taskId,
            boolean add,
            int amount,
            WiredHotelProgressPolicy policy,
            WiredProgressLimiter limiter) {
        if (manager == null || limiter == null || !allowsTask(policy, trackId, taskId)) {
            return 0;
        }

        RewardTrack track = activeTrack(manager, trackId);
        RewardTrack.Task task = track == null ? null : track.getTask(taskId);
        if (task == null) {
            return 0;
        }

        int wanted = normalizeAmount(amount);
        int given = 0;
        for (User user : bounded(users)) {
            if (!isPresent(user, room)) {
                continue;
            }
            UserRewardTrackState state = manager.stateFor(user, track);
            if (state == null || (task.isPremium() && !state.isPremium())) {
                continue;
            }
            int current = state.progressOf(taskId);
            long target = add ? (long) current + wanted : wanted;
            int requested = (int) Math.min(Integer.MAX_VALUE, target - current);
            if (requested > 0) {
                requested = limiter.acquire(
                        user.getUserInfo().getId(),
                        "reward_track:" + trackId,
                        requested,
                        policy.maxPerWindow(),
                        policy.windowMs());
                if (requested <= 0) {
                    continue;
                }
                given += requested;
            }
            if (add) {
                // Added under the state's lock: another firing or a normal action at the same moment both count.
                if (requested > 0) {
                    manager.addTaskProgress(user, track, task, requested);
                }
            } else {
                manager.setTaskProgress(user, track, task, current + requested);
            }
        }
        return given;
    }

    /**
     * Puts back to zero the tasks of the track the hotel lets wired move, for the users. Points and
     * claimed prizes stay, and levels already paid do not pay again. Returns the users reset.
     */
    public static int resetRewardTrack(
            Room room, List<User> users, RewardTrackManager manager, String trackId, WiredHotelProgressPolicy policy) {
        if (manager == null || policy == null || !policy.enabled()) {
            return 0;
        }

        RewardTrack track = activeTrack(manager, trackId);
        if (track == null) {
            return 0;
        }

        List<RewardTrack.Task> tasks = new ArrayList<>();
        for (RewardTrack.Task task : track.getTasks()) {
            if (allowsTask(policy, trackId, task.getId())) {
                tasks.add(task);
            }
        }
        if (tasks.isEmpty()) {
            return 0;
        }

        int reset = 0;
        for (User user : bounded(users)) {
            if (isPresent(user, room)) {
                manager.resetTasks(user, track, tasks);
                reset++;
            }
        }
        return reset;
    }

    /** Runs the work on the hotel's worker pool, so the wired thread never waits on the database. */
    public static void dispatch(Runnable work) {
        ThreadPooling threading = WiredPlatform.threading();
        if (threading != null) {
            threading.run(work);
        }
    }

    private static RewardTrack activeTrack(RewardTrackManager manager, String trackId) {
        if (trackId == null) {
            return null;
        }
        for (RewardTrack track : manager.activeTracks()) {
            if (track.getId().equals(trackId)) {
                return track;
            }
        }
        return null;
    }

    private static List<User> bounded(List<User> users) {
        if (users == null) {
            return List.of();
        }
        return users.size() > WiredHotelProgressPolicy.MAX_USERS_PER_FIRING
                ? users.subList(0, WiredHotelProgressPolicy.MAX_USERS_PER_FIRING)
                : users;
    }
}
