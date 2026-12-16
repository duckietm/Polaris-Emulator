package polaris.hotel.quests;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.database.SqlQueries;
import polaris.hotel.economy.EconomyLedger;
import polaris.hotel.economy.EconomyOperation;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.items.Item;
import polaris.hotel.users.LedgerWalletMutation;
import polaris.hotel.users.User;
import polaris.messages.outgoing.quests.RewardTrackClaimResultComposer;
import polaris.messages.outgoing.quests.RewardTrackPremiumPurchaseResultComposer;
import polaris.messages.outgoing.quests.RewardTrackProgressComposer;
import polaris.messages.outgoing.quests.RewardTrackTextsComposer;
import polaris.messages.outgoing.quests.RewardTracksComposer;
import polaris.messages.outgoing.users.UserCreditsComposer;
import polaris.messages.outgoing.users.UserPointsComposer;

/**
 * The AIR 13 reward track: tasks pay points at each level, points unlock prizes, an optional premium
 * pass boosts the points and opens the premium prizes.
 */
public class RewardTrackManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(RewardTrackManager.class);

    /** Task saves queued and not started yet; such a save writes the newest progress when it runs. */
    private final Set<String> pendingTaskSaves = ConcurrentHashMap.newKeySet();

    /**
     * Result codes: 0 is success, the client localizes any other value as
     * reward_track.claim.notification.fail.&lt;code&gt; or reward_track.premium.notification.fail.&lt;code&gt;,
     * so each code keeps the official client's meaning.
     */
    public static final int RESULT_OK = 0;

    /** Claim results, the official client's RewardTrackClaimResult codes. */
    public static final int CLAIM_DISABLED = 1;

    public static final int CLAIM_TRACK_NOT_FOUND = 2;
    public static final int CLAIM_REWARD_NOT_FOUND = 3;
    public static final int CLAIM_NOT_ELIGIBLE = 4;
    public static final int CLAIM_NOT_ENOUGH_POINTS = 5;
    public static final int CLAIM_ALREADY_CLAIMED = 6;
    public static final int CLAIM_FAILED = 7;
    public static final int CLAIM_PREMIUM_REQUIRED = 8;

    /** Premium purchase results, the official client's RewardTrackPremiumPurchaseResult codes. */
    public static final int PREMIUM_DISABLED = 1;

    public static final int PREMIUM_TRACK_NOT_FOUND = 2;
    public static final int PREMIUM_NOT_ELIGIBLE = 3;
    public static final int PREMIUM_NOT_AVAILABLE = 4;
    public static final int PREMIUM_ALREADY_OWNED = 5;
    public static final int PREMIUM_INVALID_SETTINGS = 6;
    public static final int PREMIUM_NOT_ENOUGH_CREDITS = 7;
    public static final int PREMIUM_NOT_ENOUGH_DIAMONDS = 8;
    public static final int PREMIUM_FAILED = 9;

    static final String PREMIUM_REASON = "reward_track.premium";
    private static final int MAX_OPERATION_ID = 96;

    private final Map<String, RewardTrack> tracks = new LinkedHashMap<>();
    private final Map<Integer, Map<String, UserRewardTrackState>> users = new ConcurrentHashMap<>();

    /** The localization texts of every track, by track id then key suffix, read with the tracks. */
    private final Map<String, Map<String, String>> texts = new ConcurrentHashMap<>();

    private final boolean persistent;

    public RewardTrackManager() {
        this(true);
        this.reload();
    }

    protected RewardTrackManager(boolean persistent) {
        this.persistent = persistent;
    }

    /**
     * Reads the tracks again and drops every cached user state, so the next request loads it from the
     * database: every change to a state is written through, nothing in the cache is newer than the rows.
     */
    public synchronized void reload() {
        this.tracks.clear();
        this.users.clear();
        this.texts.clear();
        if (!this.persistent) {
            return;
        }
        for (LoadedTrack loaded : loadFromDatabase(true)) {
            this.register(loaded.track());
        }
        this.texts.putAll(RewardTrackAdmin.loadTexts());
        LOGGER.info("Reward Track Manager -> Loaded! ({} tracks)", this.tracks.size());
    }

    /** Reloads the tracks and sends the fresh list to every client with a logged-in user. */
    public void reloadAndBroadcast() {
        this.reload();
        for (GameClient client :
                Emulator.getGameServer().getGameClientManager().getSessions().values()) {
            if (client.getUser() != null) {
                this.sendRewardTracks(client.getUser(), true);
            }
        }
    }

    /** A track row as stored, with the flag the running hotel filters on. */
    public record LoadedTrack(RewardTrack track, boolean enabled) {}

    /**
     * Reads the tracks with their tasks, levels and prizes. The hotel loads only the enabled ones;
     * the staff editor reads them all.
     */
    public static List<LoadedTrack> loadFromDatabase(boolean onlyEnabled) {
        Map<String, LoadedTrack> loaded = new LinkedHashMap<>();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement("SELECT * FROM reward_tracks"
                            + (onlyEnabled ? " WHERE enabled = 1" : "") + " ORDER BY sort_order, id");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    RewardTrack track = new RewardTrack(
                            set.getString("id"),
                            set.getString("theme"),
                            set.getInt("sort_order"),
                            set.getInt("starts_at"),
                            set.getInt("ends_at"),
                            set.getBoolean("has_premium"),
                            set.getDouble("premium_task_points_boost"),
                            set.getInt("premium_instant_points"),
                            set.getInt("premium_cost_diamonds"),
                            set.getInt("premium_cost_credits"));
                    loaded.put(track.getId(), new LoadedTrack(track, set.getBoolean("enabled")));
                }
            }
            try (PreparedStatement statement =
                            connection.prepareStatement("SELECT * FROM reward_track_tasks ORDER BY sort_order, id");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    LoadedTrack track = loaded.get(set.getString("track_id"));
                    if (track == null) {
                        continue;
                    }
                    RewardTrack.Task task = new RewardTrack.Task(
                            set.getString("id"),
                            set.getString("action_type"),
                            set.getString("parameter"),
                            set.getBoolean("premium"),
                            set.getInt("sort_order"));
                    if (task.getGoalType() == null) {
                        LOGGER.warn(
                                "Reward track task {}/{} has an unknown action type, skipped",
                                track.track().getId(),
                                task.getId());
                        continue;
                    }
                    track.track().addTask(task);
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM reward_track_task_levels ORDER BY track_id, task_id, level");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    LoadedTrack track = loaded.get(set.getString("track_id"));
                    RewardTrack.Task task = track == null ? null : track.track().getTask(set.getString("task_id"));
                    if (task != null) {
                        task.addLevel(new RewardTrack.Level(
                                set.getInt("required_count"), set.getInt("points_reward"), set.getBoolean("premium")));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM reward_track_prizes ORDER BY required_points, sort_order, id");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    LoadedTrack track = loaded.get(set.getString("track_id"));
                    if (track != null) {
                        track.track()
                                .addPrize(new RewardTrack.Prize(
                                        set.getString("id"),
                                        set.getInt("required_points"),
                                        set.getInt("product_item_type_id"),
                                        set.getString("reward_type"),
                                        set.getString("extra_params"),
                                        set.getInt("reward_amount"),
                                        set.getBoolean("premium"),
                                        set.getInt("sort_order")));
                    }
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Could not load the reward tracks", exception);
        }
        return new ArrayList<>(loaded.values());
    }

    public synchronized void register(RewardTrack track) {
        this.tracks.put(track.getId(), track);
    }

    public RewardTrack getTrack(String id) {
        return this.tracks.get(id);
    }

    /** The tracks running now, in display order. */
    public List<RewardTrack> activeTracks() {
        int now = Emulator.getIntUnixTimestamp();
        List<RewardTrack> active = new ArrayList<>();
        for (RewardTrack track : this.tracks.values()) {
            if (track.isActive(now)) {
                active.add(track);
            }
        }
        active.sort(Comparator.comparingInt(RewardTrack::getSortOrder).thenComparing(RewardTrack::getId));
        return Collections.unmodifiableList(active);
    }

    // ------------------------------------------------------------------ user state

    /** The user's state on this track, null when it could not be loaded. */
    public UserRewardTrackState stateFor(User user, RewardTrack track) {
        return this.stateFor(user.getUserInfo().getId(), track);
    }

    /** The user's state on this track, null when it could not be loaded. */
    public UserRewardTrackState stateFor(int userId, RewardTrack track) {
        Map<String, UserRewardTrackState> byTrack = this.users.computeIfAbsent(userId, _ -> new ConcurrentHashMap<>());
        // A failed load returns null and is not cached: an empty state would overwrite the stored progress.
        return byTrack.computeIfAbsent(track.getId(), trackId -> this.load(userId, trackId));
    }

    public void unload(int userId) {
        this.users.remove(userId);
    }

    /** Loads the stored state, null when the database could not be read. */
    protected UserRewardTrackState load(int userId, String trackId) {
        UserRewardTrackState state = new UserRewardTrackState(trackId, 0, false);
        if (!this.persistent) {
            return state;
        }
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT points, premium FROM users_reward_tracks WHERE user_id = ? AND track_id = ?")) {
                statement.setInt(1, userId);
                statement.setString(2, trackId);
                try (ResultSet set = statement.executeQuery()) {
                    if (set.next()) {
                        state = new UserRewardTrackState(trackId, set.getInt("points"), set.getBoolean("premium"));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT task_id, progress_count, peak_count FROM users_reward_track_tasks"
                            + " WHERE user_id = ? AND track_id = ?")) {
                statement.setInt(1, userId);
                statement.setString(2, trackId);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        state.setProgress(set.getString("task_id"), set.getInt("progress_count"));
                        state.setPeak(set.getString("task_id"), set.getInt("peak_count"));
                    }
                }
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT prize_id FROM users_reward_track_prizes WHERE user_id = ? AND track_id = ?")) {
                statement.setInt(1, userId);
                statement.setString(2, trackId);
                try (ResultSet set = statement.executeQuery()) {
                    while (set.next()) {
                        state.markClaimed(set.getString("prize_id"));
                    }
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Could not load reward track {} of user {}", trackId, userId, exception);
            return null;
        }
        return state;
    }

    /**
     * Writes the user's points and premium flag. The write runs later on a worker thread and reads the
     * state then, not when it was scheduled: queued saves may run in any order, and each one writes the
     * newest values, so a stale snapshot (an old premium save, say) can never overwrite newer points.
     */
    protected void saveTrack(int userId, UserRewardTrackState state) {
        if (!this.persistent) {
            return;
        }
        this.runPersistence(() -> {
            synchronized (state.persistenceLock()) {
                int points;
                boolean premium;
                synchronized (state) {
                    points = state.getPoints();
                    premium = state.isPremium();
                }
                this.writeTrack(userId, state.getTrackId(), points, premium);
            }
        });
    }

    /** Writes a task's progress, read from the state when the write runs, like {@link #saveTrack}. */
    protected void saveTaskProgress(int userId, UserRewardTrackState state, String taskId) {
        if (!this.persistent) {
            return;
        }
        String key = userId + ":" + state.getTrackId() + ":" + taskId;
        if (!this.pendingTaskSaves.add(key)) {
            return;
        }
        this.runPersistence(() -> {
            this.pendingTaskSaves.remove(key);
            synchronized (state.persistenceLock()) {
                int count;
                int peak;
                synchronized (state) {
                    count = state.progressOf(taskId);
                    peak = state.peakOf(taskId);
                }
                this.writeTaskProgress(userId, state.getTrackId(), taskId, count, peak);
            }
        });
    }

    /** Runs a database write off the game thread. */
    protected void runPersistence(Runnable write) {
        Emulator.getThreading().run(write);
    }

    protected void writeTrack(int userId, String trackId, int points, boolean premium) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_reward_tracks (user_id, track_id, points, premium) VALUES (?, ?, ?, ?)"
                                + " ON DUPLICATE KEY UPDATE points = VALUES(points), premium = VALUES(premium)")) {
            statement.setInt(1, userId);
            statement.setString(2, trackId);
            statement.setInt(3, points);
            statement.setBoolean(4, premium);
            statement.execute();
        } catch (SQLException exception) {
            LOGGER.error("Could not save reward track {} of user {}", trackId, userId, exception);
        }
    }

    protected void writeTaskProgress(int userId, String trackId, String taskId, int count, int peak) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO users_reward_track_tasks (user_id, track_id, task_id, progress_count, peak_count)"
                                + " VALUES (?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE progress_count ="
                                + " VALUES(progress_count), peak_count = GREATEST(peak_count, VALUES(peak_count))")) {
            statement.setInt(1, userId);
            statement.setString(2, trackId);
            statement.setString(3, taskId);
            statement.setInt(4, count);
            statement.setInt(5, Math.max(count, peak));
            statement.execute();
        } catch (SQLException exception) {
            LOGGER.error("Could not save reward track task {}/{} of user {}", trackId, taskId, userId, exception);
        }
    }

    /**
     * Writes points and premium now, before the reply, reading the newest values like {@link #saveTrack}.
     * Must not be called while holding the state's lock. False when the write failed.
     */
    protected boolean saveTrackNow(int userId, UserRewardTrackState state) {
        if (!this.persistent) {
            return true;
        }
        synchronized (state.persistenceLock()) {
            int points;
            boolean premium;
            synchronized (state) {
                points = state.getPoints();
                premium = state.isPremium();
            }
            try {
                SqlQueries.update(
                        "INSERT INTO users_reward_tracks (user_id, track_id, points, premium) VALUES (?, ?, ?, ?)"
                                + " ON DUPLICATE KEY UPDATE points = VALUES(points), premium = VALUES(premium)",
                        userId,
                        state.getTrackId(),
                        points,
                        premium);
                return true;
            } catch (RuntimeException exception) {
                LOGGER.error("Could not save reward track {} of user {}", state.getTrackId(), userId, exception);
                return false;
            }
        }
    }

    /**
     * Stores the claim before anything is granted. True only when this call inserted the row, so a
     * replay or a concurrent claim never pays twice.
     */
    protected boolean recordClaim(int userId, String trackId, String prizeId) {
        if (!this.persistent) {
            return true;
        }
        return SqlQueries.update(
                        "INSERT IGNORE INTO users_reward_track_prizes (user_id, track_id, prize_id, claimed_at)"
                                + " VALUES (?, ?, ?, ?)",
                        userId,
                        trackId,
                        prizeId,
                        Emulator.getIntUnixTimestamp())
                == 1;
    }

    /** Takes the premium payment through the ledger in one transaction; throws when it was not applied. */
    protected void applyPayment(User user, List<EconomyOperation> operations) throws SQLException {
        LedgerWalletMutation.executeBatch(user, operations);
    }

    // ------------------------------------------------------------------ operation ids

    /** Ledger id of a prize grant; fixed per prize so a replayed grant is not paid twice. */
    static String prizeOperationId(int userId, String trackId, String prizeId) {
        return operationId("reward_track:" + userId + ":", trackId + ":" + prizeId, "");
    }

    /** Ledger id of one premium debit; fixed per track so a retried purchase is not charged twice. */
    static String premiumOperationId(int userId, String trackId, String currency) {
        return operationId("reward_track_premium:" + userId + ":", trackId, ":" + currency);
    }

    static String operationId(String prefix, String key, String suffix) {
        String id = prefix + key + suffix;
        if (id.length() <= MAX_OPERATION_ID) {
            return id;
        }
        // Long ids are hashed, which keeps them deterministic within the column size.
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
            return prefix + HexFormat.of().formatHex(digest).substring(0, 40) + suffix;
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    /** The debits of the premium pass, credits first; empty when it is free. */
    static List<EconomyOperation> premiumOperations(int userId, RewardTrack track) {
        List<EconomyOperation> operations = new ArrayList<>(2);
        if (track.getPremiumCostCredits() > 0) {
            operations.add(new EconomyOperation(
                    premiumOperationId(userId, track.getId(), "credits"),
                    userId,
                    userId,
                    "credit_debit",
                    PREMIUM_REASON,
                    EconomyLedger.CREDITS,
                    -track.getPremiumCostCredits(),
                    null,
                    track.getId()));
        }
        if (track.getPremiumCostDiamonds() > 0) {
            operations.add(new EconomyOperation(
                    premiumOperationId(userId, track.getId(), "diamonds"),
                    userId,
                    userId,
                    "currency_debit",
                    PREMIUM_REASON,
                    QuestRewards.DIAMONDS_POINT_TYPE,
                    -track.getPremiumCostDiamonds(),
                    null,
                    track.getId()));
        }
        return operations;
    }

    // ------------------------------------------------------------------ wire

    public RewardTracksComposer.Track toWire(RewardTrack track, UserRewardTrackState state) {
        List<RewardTracksComposer.Task> tasks = new ArrayList<>();
        for (RewardTrack.Task task : track.getTasks()) {
            List<RewardTracksComposer.Level> levels = new ArrayList<>();
            for (RewardTrack.Level level : task.getLevels()) {
                levels.add(
                        new RewardTracksComposer.Level(level.requiredCount(), level.pointsReward(), level.premium()));
            }
            tasks.add(new RewardTracksComposer.Task(
                    task.getId(),
                    task.getActionType(),
                    task.getParameter(),
                    state.progressOf(task.getId()),
                    task.isPremium(),
                    levels));
        }
        List<RewardTracksComposer.Prize> prizes = new ArrayList<>();
        boolean complete = true;
        boolean premiumComplete = true;
        for (RewardTrack.Prize prize : track.getPrizes()) {
            boolean claimed = state.isClaimed(prize.getId());
            if (!claimed) {
                if (prize.isPremium()) {
                    premiumComplete = false;
                } else {
                    complete = false;
                }
            }
            // A furni prize travels with its sprite id and "<s|i>:<name>", what the client needs to draw it.
            int productItemTypeId = prize.getProductItemTypeId();
            String extraParams = prize.getExtraParams();
            if (QuestRewards.TYPE_FURNI.equalsIgnoreCase(prize.getRewardType())
                    && Emulator.getGameEnvironment() != null) {
                Item item = Emulator.getGameEnvironment().getItemManager().getItem(prize.getExtraParams());
                if (item != null) {
                    productItemTypeId = item.getSpriteId();
                    extraParams = item.getType().code.toLowerCase() + ":" + item.getName();
                }
            }
            // A Habbicon prize travels with its id as the product item type.
            if (QuestRewards.TYPE_HABBICON.equalsIgnoreCase(prize.getRewardType())) {
                productItemTypeId = QuestRewards.habbiconIdOf(prize.getExtraParams());
            }
            // A bot or a pet prize travels with its figure, what the client draws it from.
            if (QuestRewards.TYPE_BOT.equalsIgnoreCase(prize.getRewardType())) {
                CompanionPrize.Bot bot = CompanionPrize.bot(prize.getExtraParams());
                if (bot != null) extraParams = bot.figure();
            }
            if (QuestRewards.TYPE_PET.equalsIgnoreCase(prize.getRewardType())) {
                CompanionPrize.Pet pet = CompanionPrize.pet(prize.getExtraParams());
                if (pet != null) extraParams = pet.figure();
            }
            prizes.add(new RewardTracksComposer.Prize(
                    prize.getId(),
                    prize.getRequiredPoints(),
                    productItemTypeId,
                    prize.getRewardType(),
                    extraParams,
                    prize.getRewardAmount(),
                    prize.isPremium(),
                    state.isPrizeAvailable(prize),
                    claimed));
        }
        return new RewardTracksComposer.Track(
                track.getId(),
                track.getTheme(),
                state.getPoints(),
                track.hasPremium(),
                track.getPremiumTaskPointsBoost(),
                track.getPremiumInstantPoints(),
                track.getPremiumCostDiamonds(),
                track.getPremiumCostCredits(),
                state.isPremium(),
                complete,
                !track.hasPremium() || (complete && premiumComplete),
                tasks,
                prizes);
    }

    public RewardTracksComposer rewardTracks(User user, boolean reload) {
        List<RewardTracksComposer.Track> wire = new ArrayList<>();
        for (RewardTrack track : this.activeTracks()) {
            UserRewardTrackState state = this.stateFor(user, track);
            if (state != null) {
                wire.add(this.toWire(track, state));
            }
        }
        return new RewardTracksComposer(this.tracks.isEmpty(), wire, reload);
    }

    public void sendRewardTracks(User user, boolean reload) {
        user.getClient().sendResponse(new RewardTrackTextsComposer(this.activeTexts()));
        user.getClient().sendResponse(this.rewardTracks(user, reload));
    }

    /**
     * Login: the official client never asks for the tracks, the hotel pushes them once the user is in,
     * so the progress menu can count the claimable rewards and the progress packets find their track.
     * A track that cannot be read must not break the login, so a failure is only logged.
     */
    public void sendRewardTracksOnLogin(User user) {
        if (user == null || user.getClient() == null) {
            return;
        }
        try {
            this.sendRewardTracks(user, false);
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Could not send the reward tracks to user {}",
                    user.getUserInfo().getId(),
                    exception);
        }
    }

    /** The texts of the active tracks as full localization keys, "reward_track.&lt;track&gt;.&lt;key&gt;". */
    public Map<String, String> activeTexts() {
        Map<String, String> full = new LinkedHashMap<>();
        for (RewardTrack track : this.activeTracks()) {
            for (Map.Entry<String, String> entry :
                    this.texts.getOrDefault(track.getId(), Map.of()).entrySet()) {
                full.put("reward_track." + track.getId() + "." + entry.getKey(), entry.getValue());
            }
        }
        return full;
    }

    // ------------------------------------------------------------------ actions

    /**
     * Staff hand: adds (or, negative, removes) points on a track; the total never goes below zero.
     * Returns the points the user has afterwards, -1 when the user's track could not be loaded. The
     * user's window follows when they are online.
     */
    public int adjustPoints(User user, RewardTrack track, int delta) {
        UserRewardTrackState state = this.stateFor(user, track);
        if (state == null) {
            return -1;
        }
        synchronized (state) {
            state.addPoints(delta);
        }
        this.saveTrack(user.getUserInfo().getId(), state);
        if (user.getClient() != null) {
            this.sendRewardTracks(user, false);
        }
        return state.getPoints();
    }

    /**
     * RCON / CMS hand: adds points on a track for a user online or offline, as {@link #adjustPoints} does in game,
     * so the prizes up to the new total can be claimed. A state held in memory takes the points and is saved before
     * the answer; otherwise the stored row is raised in the database without loading the user (no load can run
     * meanwhile), so a grant to many offline users keeps nothing in memory. The total stops at the largest int.
     * False when nothing was written. The caller refreshes an online user's window.
     */
    public boolean givePoints(int userId, RewardTrack track, int amount) {
        if (userId <= 0 || track == null || amount <= 0) {
            return false;
        }
        UserRewardTrackState[] held = new UserRewardTrackState[1];
        boolean[] stored = new boolean[1];
        // compute blocks the stateFor load of this user and track while the row is written.
        this.users.compute(userId, (id, byTrack) -> {
            if (byTrack == null) {
                stored[0] = this.addStoredPoints(userId, track.getId(), amount);
                return null;
            }
            byTrack.compute(track.getId(), (trackId, state) -> {
                if (state == null) {
                    stored[0] = this.addStoredPoints(userId, trackId, amount);
                }
                held[0] = state;
                return state;
            });
            return byTrack;
        });
        UserRewardTrackState state = held[0];
        if (state == null) {
            return stored[0];
        }
        int given;
        synchronized (state) {
            given = (int) Math.min(amount, Math.max(0L, (long) Integer.MAX_VALUE - state.getPoints()));
            state.addPoints(given);
        }
        if (!this.saveTrackNow(userId, state)) {
            synchronized (state) {
                state.addPoints(-given);
            }
            return false;
        }
        return true;
    }

    /** Raises the stored points of a user whose state is not in memory; false when the write failed. */
    protected boolean addStoredPoints(int userId, String trackId, int amount) {
        if (!this.persistent) {
            return true;
        }
        try {
            SqlQueries.update(
                    "INSERT INTO users_reward_tracks (user_id, track_id, points, premium) VALUES (?, ?, ?, 0)"
                            + " ON DUPLICATE KEY UPDATE points = LEAST(points + VALUES(points), 2147483647)",
                    userId,
                    trackId,
                    amount);
            return true;
        } catch (RuntimeException exception) {
            LOGGER.error("Could not give reward track {} points to user {}", trackId, userId, exception);
            return false;
        }
    }

    public void progress(User user, QuestGoalType goalType, int amount) {
        if (user == null || goalType == null || amount < 1 || this.tracks.isEmpty()) {
            return;
        }
        for (RewardTrack track : this.activeTracks()) {
            UserRewardTrackState state = this.stateFor(user, track);
            if (state == null) {
                continue;
            }
            for (RewardTrack.Task task : track.getTasks()) {
                if (task.getGoalType() != goalType || (task.isPremium() && !state.isPremium())) {
                    continue;
                }
                int before = state.progressOf(task.getId());
                if (task.isComplete(before)) {
                    continue;
                }
                this.moveTask(user, track, state, task, (int) Math.min(Integer.MAX_VALUE, (long) before + amount));
            }
        }
    }

    /**
     * Wired: moves one task's progress to {@code target}. Levels pay only past the highest count the
     * task ever reached, so lowering or resetting it and climbing again pays nothing twice. A premium
     * task does not move for a user without the pass. Returns the progress afterwards.
     */
    public int setTaskProgress(User user, RewardTrack track, RewardTrack.Task task, int target) {
        if (user == null || track == null || task == null) {
            return 0;
        }
        UserRewardTrackState state = this.stateFor(user, track);
        if (state == null) {
            return 0;
        }
        if (task.isPremium() && !state.isPremium()) {
            return state.progressOf(task.getId());
        }
        return this.moveTask(user, track, state, task, Math.max(0, target));
    }

    /** Wired: puts the tasks back to zero. Points, claims and the levels already paid stay. */
    public void resetTasks(User user, RewardTrack track, Collection<RewardTrack.Task> tasks) {
        if (user == null || track == null || tasks == null) {
            return;
        }
        UserRewardTrackState state = this.stateFor(user, track);
        if (state == null) {
            return;
        }
        for (RewardTrack.Task task : tasks) {
            if (state.progressOf(task.getId()) > 0) {
                this.moveTask(user, track, state, task, 0);
            }
        }
    }

    private int moveTask(User user, RewardTrack track, UserRewardTrackState state, RewardTrack.Task task, int after) {
        int points;
        int total;
        // Wired firings run on worker threads; one move at a time per user and track pays a level once.
        synchronized (state) {
            int before = state.progressOf(task.getId());
            if (after == before) {
                return after;
            }
            int previousPeak = state.peakOf(task.getId());
            state.setProgress(task.getId(), after);
            points = after > previousPeak ? track.pointsFor(task, previousPeak, after, state.isPremium()) : 0;
            if (points > 0) {
                state.addPoints(points);
            }
            total = state.getPoints();
        }
        int userId = user.getUserInfo().getId();
        if (points > 0) {
            this.saveTrack(userId, state);
        }
        this.saveTaskProgress(userId, state, task.getId());
        if (user.getClient() != null) {
            user.getClient().sendResponse(new RewardTrackProgressComposer(track.getId(), task.getId(), after, total));
        }
        return after;
    }

    /** ClaimRewardTrackPrize(trackId, rewardId). */
    public int claim(User user, String trackId, String prizeId) {
        RewardTrack track = this.tracks.get(trackId);
        RewardTrack.Prize prize = track == null ? null : track.getPrize(prizeId);
        UserRewardTrackState state = prize == null ? null : this.stateFor(user, track);
        int result;
        if (track == null) {
            result = CLAIM_TRACK_NOT_FOUND;
        } else if (prize == null) {
            result = CLAIM_REWARD_NOT_FOUND;
        } else if (state == null) {
            result = CLAIM_FAILED;
        } else {
            synchronized (state) {
                result = this.claimLoaded(user, track, prize, state);
            }
            if (result == RESULT_OK) {
                QuestRewards.grantTyped(
                        user,
                        prize.getRewardType(),
                        prize.getExtraParams(),
                        prize.getRewardAmount(),
                        prizeOperationId(user.getUserInfo().getId(), trackId, prizeId));
            }
        }
        user.getClient().sendResponse(new RewardTrackClaimResultComposer(trackId, prizeId, result));
        return result;
    }

    /** Checks the prize and stores the claim; RESULT_OK only when this call stored it. */
    private int claimLoaded(User user, RewardTrack track, RewardTrack.Prize prize, UserRewardTrackState state) {
        if (state.isClaimed(prize.getId())) {
            return CLAIM_ALREADY_CLAIMED;
        }
        if (state.isPrizeLocked(prize)) {
            return CLAIM_PREMIUM_REQUIRED;
        }
        if (state.getPoints() < prize.getRequiredPoints()) {
            return CLAIM_NOT_ENOUGH_POINTS;
        }
        int userId = user.getUserInfo().getId();
        boolean inserted;
        try {
            inserted = this.recordClaim(userId, track.getId(), prize.getId());
        } catch (RuntimeException exception) {
            LOGGER.error(
                    "Could not save reward track claim {}/{} of user {}",
                    track.getId(),
                    prize.getId(),
                    userId,
                    exception);
            return CLAIM_FAILED;
        }
        state.markClaimed(prize.getId());
        return inserted ? RESULT_OK : CLAIM_ALREADY_CLAIMED;
    }

    /** PurchaseRewardTrackPremium(trackId): pays the diamonds and/or credits, unlocks the premium tier. */
    public int purchasePremium(User user, String trackId) {
        RewardTrack track = this.tracks.get(trackId);
        // Premium is sold for a running season only: not for one that has not started or has already ended.
        if (track != null && !this.activeTracks().contains(track)) {
            track = null;
        }
        UserRewardTrackState state = track == null || !track.hasPremium() ? null : this.stateFor(user, track);
        int result;
        int points = 0;
        if (track == null) {
            result = PREMIUM_TRACK_NOT_FOUND;
        } else if (!track.hasPremium()) {
            result = PREMIUM_NOT_AVAILABLE;
        } else if (state == null) {
            result = PREMIUM_FAILED;
        } else {
            synchronized (state) {
                points = state.getPoints();
                if (state.isPremium()) {
                    result = PREMIUM_ALREADY_OWNED;
                } else {
                    result = missingCurrency(user, track);
                }
            }
            if (result == RESULT_OK) {
                // Paid outside the state lock; the fixed ledger ids make a concurrent second purchase a no-op.
                result = this.payPremium(user, track);
            }
            if (result == RESULT_OK) {
                synchronized (state) {
                    if (state.isPremium()) {
                        result = PREMIUM_ALREADY_OWNED;
                    } else {
                        state.setPremium(true);
                        state.addPoints(track.getPremiumInstantPoints());
                    }
                    points = state.getPoints();
                }
            }
            if (result == RESULT_OK) {
                int userId = user.getUserInfo().getId();
                if (!this.saveTrackNow(userId, state)) {
                    // Paid already: keep the pass and retry the write in the background.
                    this.saveTrack(userId, state);
                }
            }
        }
        user.getClient().sendResponse(new RewardTrackPremiumPurchaseResultComposer(trackId, result, points));
        if (result == RESULT_OK) {
            this.sendRewardTracks(user, false);
        }
        return result;
    }

    /** RESULT_OK when the user can pay the pass, otherwise the code of the currency that is short. */
    private static int missingCurrency(User user, RewardTrack track) {
        if (user.getUserInfo().getCredits() < track.getPremiumCostCredits()) {
            return PREMIUM_NOT_ENOUGH_CREDITS;
        }
        if (user.getUserInfo().getCurrencyAmount(QuestRewards.DIAMONDS_POINT_TYPE) < track.getPremiumCostDiamonds()) {
            return PREMIUM_NOT_ENOUGH_DIAMONDS;
        }
        return RESULT_OK;
    }

    private int payPremium(User user, RewardTrack track) {
        List<EconomyOperation> operations = premiumOperations(user.getUserInfo().getId(), track);
        if (operations.isEmpty()) {
            return RESULT_OK;
        }
        try {
            this.applyPayment(user, operations);
        } catch (IllegalArgumentException _) {
            // The ledger refused a balance: name the short currency when the cached wallet shows it.
            int missing = missingCurrency(user, track);
            return missing == RESULT_OK ? PREMIUM_FAILED : missing;
        } catch (SQLException | RuntimeException exception) {
            LOGGER.error(
                    "Could not take the reward track {} premium payment of user {}",
                    track.getId(),
                    user.getUserInfo().getId(),
                    exception);
            return PREMIUM_FAILED;
        }
        if (user.getClient() != null) {
            for (EconomyOperation operation : operations) {
                if (operation.currencyType() == EconomyLedger.CREDITS) {
                    user.getClient().sendResponse(new UserCreditsComposer(user));
                } else {
                    user.getClient()
                            .sendResponse(new UserPointsComposer(
                                    user.getUserInfo().getCurrencyAmount(operation.currencyType()),
                                    operation.delta(),
                                    operation.currencyType()));
                }
            }
        }
        return RESULT_OK;
    }
}
