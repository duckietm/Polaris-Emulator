package polaris.hotel.quests;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.IntFunction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.WiredPlatform;
import polaris.hotel.GameEnvironment;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;
import polaris.messages.outgoing.quests.ActiveDailyTasksComposer;
import polaris.messages.outgoing.quests.DailyTaskUpdatedComposer;
import polaris.messages.outgoing.quests.DailyTasksAddedComposer;
import polaris.threading.ThreadPooling;

/**
 * The AIR 13 daily tasks ("daily reward" window): every enabled task is offered every UTC day, the
 * user repeats it, claims the reward, and the bonus task counts the claims.
 */
public class DailyTaskManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(DailyTaskManager.class);

    /** How many days a completed task can still be claimed after its own day. */
    static final int UNCLAIMED_DAYS = 7;

    /** The seconds left the client reads as "of an earlier day": it lists the task under the unclaimed rewards. */
    static final int EXPIRED_SECONDS = -1;

    /** Saves queued and not started yet; such a save writes the newest values when it runs. */
    private final Set<String> pendingSaves = ConcurrentHashMap.newKeySet();

    private static final int UNCLAIMED_ID_STEP = 1_000_000;
    private static final int UNCLAIMED_ID_DAYS = 1_000;

    /** The tasks of one user for one day. */
    public static final class UserDailyTasks {
        private final int userId;
        private final String day;
        private final Map<Integer, UserDailyTaskState> tasks = new ConcurrentHashMap<>();
        /** Completed tasks of earlier days whose reward was not claimed, by their {@link #unclaimedId}. */
        private final Map<Integer, UserDailyTaskState> unclaimed = new ConcurrentHashMap<>();

        private final boolean unread;

        public UserDailyTasks(int userId, String day) {
            this(userId, day, false);
        }

        private UserDailyTasks(int userId, String day, boolean unread) {
            this.userId = userId;
            this.day = day;
            this.unread = unread;
        }

        /** Whether the database could not be read: it shows an empty day, and nothing may be counted on it. */
        boolean isUnread() {
            return this.unread;
        }

        public int getUserId() {
            return this.userId;
        }

        public String getDay() {
            return this.day;
        }

        public UserDailyTaskState get(int taskId) {
            return this.tasks.get(taskId);
        }

        void keepUnclaimed(UserDailyTaskState state) {
            this.unclaimed.putIfAbsent(unclaimedId(state), state);
        }

        public UserDailyTaskState getOrCreate(int taskId) {
            return this.tasks.computeIfAbsent(
                    taskId, id -> new UserDailyTaskState(id, this.day, 0, UserDailyTaskState.STATUS_OPEN));
        }

        public void put(UserDailyTaskState state) {
            this.tasks.put(state.getTaskId(), state);
        }
    }

    private final Map<Integer, DailyTask> tasks = new LinkedHashMap<>();
    private final Map<Integer, UserDailyTasks> users = new ConcurrentHashMap<>();
    private final boolean persistent;

    public DailyTaskManager() {
        this(true);
        this.reload();
        this.scheduleDayTurn();
    }

    protected DailyTaskManager(boolean persistent) {
        this.persistent = persistent;
    }

    public synchronized void reload() {
        this.tasks.clear();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT * FROM daily_tasks WHERE enabled = 1 ORDER BY is_bonus, sort_order, id");
                ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                DailyTask task = DailyTask.fromResultSet(set);
                if (task.getGoalType() == null) {
                    LOGGER.warn("Daily task {} has an unknown goal type, skipped", task.getId());
                    continue;
                }
                this.register(task);
            }
        } catch (SQLException exception) {
            LOGGER.error("Could not load the daily tasks", exception);
        }
        LOGGER.info("Daily Task Manager -> Loaded! ({} tasks)", this.tasks.size());
    }

    public synchronized void register(DailyTask task) {
        this.tasks.put(task.getId(), task);
    }

    public List<DailyTask> getTasks() {
        List<DailyTask> ordered = new ArrayList<>(this.tasks.values());
        ordered.sort(Comparator.comparing(DailyTask::isBonus)
                .thenComparingInt(DailyTask::getSortOrder)
                .thenComparingInt(DailyTask::getId));
        return Collections.unmodifiableList(ordered);
    }

    public DailyTask getTask(int id) {
        return this.tasks.get(id);
    }

    // ------------------------------------------------------------------ day helpers

    public static String today() {
        return LocalDate.now(ZoneOffset.UTC).toString();
    }

    /** Seconds until the next UTC midnight, when the tasks refresh. */
    public static int secondsLeftToday() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime midnight = now.toLocalDate().plusDays(1).atStartOfDay(ZoneOffset.UTC);
        return (int) Math.max(0, midnight.toEpochSecond() - now.toEpochSecond());
    }

    // ------------------------------------------------------------------ user state

    public UserDailyTasks stateFor(User user) {
        return this.stateFor(user.getUserInfo().getId());
    }

    /**
     * The UTC day turned: the cached days of earlier days are dropped (the next read loads the new day), and a user in a
     * room with a daily task variable hears its reset. Users not online are only dropped.
     */
    void turnDay(IntFunction<User> onlineUsers) {
        String day = today();
        for (UserDailyTasks cached : List.copyOf(this.users.values())) {
            if (cached.getDay().equals(day)) {
                continue;
            }
            User user = onlineUsers.apply(cached.getUserId());
            Runnable announce = WiredQuestVariables.watchDayTurn(user, this, cached);
            this.users.remove(cached.getUserId(), cached);
            announce.run();
        }
    }

    /** Runs {@link #turnDay} just after every UTC midnight on the hotel's scheduler, while there is one. */
    private void scheduleDayTurn() {
        ThreadPooling threading = WiredPlatform.threading();
        if (threading == null) {
            return;
        }
        threading.run(
                () -> {
                    try {
                        this.turnDay(WiredQuestVariables.onlineUsers());
                    } catch (RuntimeException exception) {
                        LOGGER.error("Could not turn the daily tasks' day", exception);
                    } finally {
                        this.scheduleDayTurn();
                    }
                },
                (secondsLeftToday() + 1) * 1000L);
    }

    public UserDailyTasks stateFor(int userId) {
        String day = today();
        UserDailyTasks state = this.users.get(userId);
        if (state == null || !state.getDay().equals(day)) {
            UserDailyTasks earlier = state;
            state = this.load(userId, day);
            // Not kept, so the next call reads again: an empty day kept here counted its tasks from zero and paid the
            // rewards already claimed a second time.
            if (state == null) return new UserDailyTasks(userId, day, true);
            if (earlier != null) this.carryOver(earlier, state);
            this.users.put(userId, state);
        }
        return state;
    }

    /** The id an earlier day's task travels under: task ids repeat every day, and today's is on the list too. */
    static int unclaimedId(UserDailyTaskState state) {
        return state.getTaskId()
                + UNCLAIMED_ID_STEP
                        * (1 + (int) (LocalDate.parse(state.getDay()).toEpochDay() % UNCLAIMED_ID_DAYS));
    }

    /** Whether the day is over and its completed tasks can still be claimed today. */
    static boolean isClaimableDay(String taskDay, String day) {
        return taskDay.compareTo(day) < 0
                && taskDay.compareTo(
                                LocalDate.parse(day).minusDays(UNCLAIMED_DAYS).toString())
                        >= 0;
    }

    /** The day turned while the user was online: what was completed stays claimable, stored already or not. */
    private void carryOver(UserDailyTasks earlier, UserDailyTasks today) {
        List<UserDailyTaskState> states = new ArrayList<>(earlier.unclaimed.values());
        states.addAll(earlier.tasks.values());
        for (UserDailyTaskState state : states) {
            if (state.isClaimable() && isClaimableDay(state.getDay(), today.getDay())) today.keepUnclaimed(state);
        }
    }

    public void unload(int userId) {
        this.users.remove(userId);
    }

    /** The user's stored tasks of the day; null when the database could not be read. */
    UserDailyTasks load(int userId, String day) {
        UserDailyTasks state = new UserDailyTasks(userId, day);
        if (!this.persistent) {
            return state;
        }
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT * FROM users_daily_tasks WHERE user_id = ? AND (task_day = ?"
                                + " OR (task_day < ? AND task_day >= ? AND status = ?))")) {
            statement.setInt(1, userId);
            statement.setString(2, day);
            statement.setString(3, day);
            statement.setString(
                    4, LocalDate.parse(day).minusDays(UNCLAIMED_DAYS).toString());
            statement.setInt(5, UserDailyTaskState.STATUS_COMPLETED);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    UserDailyTaskState row = new UserDailyTaskState(
                            set.getInt("task_id"),
                            set.getString("task_day"),
                            set.getInt("repeats"),
                            set.getInt("status"));
                    if (row.getDay().equals(day)) state.put(row);
                    else state.keepUnclaimed(row);
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Could not load the daily tasks of user {}", userId, exception);
            return null;
        }
        return state;
    }

    protected void save(int userId, UserDailyTaskState state) {
        if (!this.persistent) {
            return;
        }
        String key = userId + ":" + state.getTaskId() + ":" + state.getDay();
        if (!this.pendingSaves.add(key)) {
            return;
        }
        Emulator.getThreading().run(() -> {
            this.pendingSaves.remove(key);
            this.write(userId, state);
        });
    }

    /** Stores a task's state now; false when the database refused it. */
    protected boolean write(int userId, UserDailyTaskState state) {
        if (!this.persistent) {
            return true;
        }
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            return write(connection, userId, state);
        } catch (SQLException exception) {
            LOGGER.error("Could not save daily task {} of user {}", state.getTaskId(), userId, exception);
            return false;
        }
    }

    /** A claimed task stays claimed: a save that waited may still carry the state from before the claim. */
    private static boolean write(Connection connection, int userId, UserDailyTaskState state) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO users_daily_tasks (user_id, task_id, task_day, repeats, status, updated_at)"
                        + " VALUES (?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE repeats = VALUES(repeats),"
                        + " status = GREATEST(status, VALUES(status)), updated_at = VALUES(updated_at)")) {
            statement.setInt(1, userId);
            statement.setInt(2, state.getTaskId());
            statement.setString(3, state.getDay());
            statement.setInt(4, state.getRepeats());
            statement.setInt(5, state.getStatus());
            statement.setInt(6, Emulator.getIntUnixTimestamp());
            statement.execute();
            return true;
        }
    }

    /** Stores a claim together with its reward; false when the database refused it. */
    private boolean storeClaim(int userId, UserDailyTaskState state, List<PendingReward> rewards) {
        PendingRewardStore store = this.persistent ? PendingRewardStore.ofHotel() : null;
        if (store == null) {
            return this.write(userId, state);
        }
        try {
            return store.store(connection -> write(connection, userId, state), rewards, WiredPlatform.unixTimestamp());
        } catch (SQLException | RuntimeException exception) {
            LOGGER.error("Could not claim daily task {} of user {}", state.getTaskId(), userId, exception);
            return false;
        }
    }

    /** Ledger id of a daily task reward: fixed per user, day and task, so the reward is paid at most once. */
    static String claimOperationId(int userId, String day, int taskId) {
        return "daily_task:" + userId + ":" + day + ":" + taskId;
    }

    // ------------------------------------------------------------------ wire

    public ActiveDailyTasksComposer.Task toWire(DailyTask task, UserDailyTasks state) {
        return this.toWire(task, task.getId(), state.get(task.getId()), secondsLeftToday());
    }

    private ActiveDailyTasksComposer.Task toWire(DailyTask task, int id, UserDailyTaskState progress, int secondsLeft) {
        int repeats = progress == null ? 0 : Math.min(progress.getRepeats(), task.getRequiredRepeats());
        int status = progress == null ? UserDailyTaskState.STATUS_OPEN : progress.getStatus();
        return new ActiveDailyTasksComposer.Task(
                id,
                task.getCode(),
                task.getGoalType().actionType(),
                task.isBonus(),
                task.getImageVersion(),
                task.getCatalogName(),
                task.getRequiredRepeats(),
                repeats,
                status,
                secondsLeft,
                List.of(QuestRewards.dailyTaskRewardWire(
                        task.getRewardType(), task.getRewardExtra(), task.getRewardAmount(), this::lookupItem)));
    }

    private Item lookupItem(String name) {
        GameEnvironment environment = WiredPlatform.gameEnvironment();
        return (environment == null || environment.getItemManager() == null)
                ? null
                : environment.getItemManager().getItem(name);
    }

    public List<ActiveDailyTasksComposer.Task> activeTasks(User user) {
        UserDailyTasks state = this.stateFor(user);
        List<ActiveDailyTasksComposer.Task> wire = new ArrayList<>();
        for (DailyTask task : this.getTasks()) {
            wire.add(this.toWire(task, state));
        }
        state.unclaimed.forEach((id, progress) -> {
            DailyTask task = this.tasks.get(progress.getTaskId());
            if (task != null && progress.isClaimable()) wire.add(this.toWire(task, id, progress, EXPIRED_SECONDS));
        });
        return wire;
    }

    public void sendActiveTasks(User user) {
        user.getClient().sendResponse(new ActiveDailyTasksComposer(this.activeTasks(user)));
    }

    /** How many tasks are completed but not claimed yet (the unseen badge of the client). */
    public int claimableCount(User user) {
        UserDailyTasks state = this.stateFor(user);
        int count = 0;
        for (DailyTask task : this.tasks.values()) {
            UserDailyTaskState progress = state.get(task.getId());
            if (progress != null && progress.isClaimable()) {
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ actions

    public void progress(User user, QuestGoalType goalType, int amount) {
        if (user == null || goalType == null || amount < 1 || this.tasks.isEmpty()) {
            return;
        }
        boolean counted = false;
        for (DailyTask task : this.tasks.values()) {
            counted |= task.getGoalType() == goalType;
        }
        if (!counted) {
            return;
        }
        // The daily task variables in the user's room hear the progress, as a wired write would.
        Runnable announce = WiredQuestVariables.watch(user, this);
        try {
            this.progressTasks(user, goalType, amount);
        } finally {
            announce.run();
        }
    }

    private void progressTasks(User user, QuestGoalType goalType, int amount) {
        UserDailyTasks state = this.stateFor(user);
        if (state.isUnread()) {
            return;
        }
        for (DailyTask task : this.tasks.values()) {
            if (task.getGoalType() != goalType) {
                continue;
            }
            UserDailyTaskState progress = state.getOrCreate(task.getId());
            if (!progress.isOpen()) {
                continue;
            }
            progress.setRepeats(progress.getRepeats() + amount);
            boolean justCompleted = false;
            if (progress.getRepeats() >= task.getRequiredRepeats()) {
                progress.setRepeats(task.getRequiredRepeats());
                progress.setStatus(UserDailyTaskState.STATUS_COMPLETED);
                justCompleted = true;
            }
            this.save(state.getUserId(), progress);
            user.getClient()
                    .sendResponse(new DailyTaskUpdatedComposer(
                            task.getId(), progress.getRepeats(), progress.getStatus(), secondsLeftToday()));

            // The bonus task is the one the day builds up to, so its unlocking is announced rather
            // than left to a status change nobody watches: that is what the client celebrates.
            if (justCompleted && task.isBonus()) {
                user.getClient().sendResponse(new DailyTasksAddedComposer(List.of(this.toWire(task, state))));
            }
        }
    }

    /**
     * Sets today's repeats of an open task from a wired daily task variable (0..required). Reaching the requirement
     * completes it as {@link #progress} does; claiming stays the user's. False when the task is not open today or
     * keeps its repeats.
     */
    boolean setWiredRepeats(User user, DailyTask task, int value) {
        if (user == null || task == null || this.tasks.get(task.getId()) != task) {
            return false;
        }
        Runnable announce = WiredQuestVariables.watch(user, this);
        try {
            return this.setWiredRepeatsChecked(user, task, value);
        } finally {
            announce.run();
        }
    }

    private boolean setWiredRepeatsChecked(User user, DailyTask task, int value) {
        UserDailyTasks state = this.stateFor(user);
        if (state.isUnread()) {
            return false;
        }
        UserDailyTaskState progress;
        boolean completed;
        synchronized (state) {
            progress = state.getOrCreate(task.getId());
            int target = Math.clamp(value, 0, task.getRequiredRepeats());
            if (!progress.isOpen() || progress.getRepeats() == target) {
                return false;
            }
            progress.setRepeats(target);
            completed = target >= task.getRequiredRepeats();
            if (completed) {
                progress.setStatus(UserDailyTaskState.STATUS_COMPLETED);
            }
        }
        this.save(state.getUserId(), progress);
        user.getClient()
                .sendResponse(new DailyTaskUpdatedComposer(
                        task.getId(), progress.getRepeats(), progress.getStatus(), secondsLeftToday()));
        if (completed && task.isBonus()) {
            user.getClient().sendResponse(new DailyTasksAddedComposer(List.of(this.toWire(task, state))));
        }
        return true;
    }

    /** ClaimDailyTask: pays the reward of a completed task; the client learns it from the status update. */
    public boolean claim(User user, int taskId) {
        UserDailyTasks state = this.stateFor(user);
        UserDailyTaskState earlier = state.unclaimed.get(taskId);
        DailyTask task = this.tasks.get(earlier == null ? taskId : earlier.getTaskId());
        if (task == null) {
            return false;
        }
        UserDailyTaskState progress = earlier == null ? state.get(taskId) : earlier;
        if (progress == null || !progress.isClaimable()) {
            return false;
        }
        List<PendingReward> rewards = List.of(PendingReward.typed(
                claimOperationId(state.getUserId(), progress.getDay(), task.getId()),
                user,
                task.getRewardType(),
                task.getRewardExtra(),
                task.getRewardAmount(),
                true));
        // Claimed under the day's lock and stored before anything is paid: two claims cannot both pass, and a claim
        // the database did not take is undone instead of paying a reward the next login would offer again.
        synchronized (state) {
            if (!progress.isClaimable()) {
                return false;
            }
            progress.setStatus(UserDailyTaskState.STATUS_CLAIMED);
            if (!this.storeClaim(state.getUserId(), progress, rewards)) {
                progress.setStatus(UserDailyTaskState.STATUS_COMPLETED);
                return false;
            }
        }
        QuestRewards.handOut(user, rewards, this.persistent);
        user.getClient()
                .sendResponse(new DailyTaskUpdatedComposer(
                        taskId,
                        progress.getRepeats(),
                        progress.getStatus(),
                        earlier == null ? secondsLeftToday() : EXPIRED_SECONDS));
        if (earlier == null && !task.isBonus()) {
            QuestProgressEvents.dailyTaskClaimed(user);
        }
        return true;
    }
}
