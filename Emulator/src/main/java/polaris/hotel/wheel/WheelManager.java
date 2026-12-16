package polaris.hotel.wheel;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.StringJoiner;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.database.SqlQueries;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

public class WheelManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(WheelManager.class);
    private static final int RECENT_KEEP = 50;
    private static final int SECONDS_PER_DAY = 86400;

    public static final Set<String> VALID_PRIZE_TYPES = Set.of("credits", "points", "spin", "item", "badge", "nothing");
    public static final int MAX_PRIZES_PER_SAVE = 64;
    public static final int MAX_STRING_LEN = 64;
    public static final int MAX_PRIZE_AMOUNT = 1_000_000;
    public static final int MAX_ITEM_QUANTITY = 100;
    public static final int MAX_WEIGHT = 1_000_000;
    public static final int MAX_EXTRA_SPINS = 10_000;
    private static final long MIN_SPIN_INTERVAL_MS = 1500L;

    /**
     * The prizes and their total weight, swapped in whole by a reload. Clearing and refilling one shared list while a
     * spin was picking from it threw (index or concurrent modification) after the spin had already been used.
     */
    private record PrizeTable(List<WheelPrize> prizes, int totalWeight) {}

    private volatile PrizeTable prizeTable = new PrizeTable(List.of(), 0);
    private int freeSpinsPerDay = 1;
    private int spinCost = 50;
    private int spinCostType = 5;
    private ConfigurationManager config;

    private final ConcurrentHashMap<Integer, Long> lastSpinAt = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Integer, WheelUserState> userStateCache = new ConcurrentHashMap<>();
    // One lock per user: the methods were synchronized on the manager, so every player waited on the database writes
    // of every other player's spin.
    private final ConcurrentHashMap<Integer, Object> userLocks = new ConcurrentHashMap<>();
    private final java.util.concurrent.CopyOnWriteArrayList<WheelRecentWin> recentWinsCache =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    public WheelManager() {
        long millis = System.currentTimeMillis();
        this.reload();
        LOGGER.info("Wheel Manager -> Loaded! ({} MS)", System.currentTimeMillis() - millis);
    }

    public void reload() {
        this.loadSettings();
        this.loadPrizes();
        this.loadRecentWins();
    }

    private void loadSettings() {
        ConfigurationManager configuration = Emulator.getConfig();

        this.config = configuration;
        this.freeSpinsPerDay = configuration.getInt("wheel.free_spins_per_day", 1);
        this.spinCost = configuration.getInt("wheel.spin_cost", 50);
        this.spinCostType = configuration.getInt("wheel.spin_cost_type", 5);
    }

    /**
     * {@code wheel.enabled}: 0 turns the fortune wheel off, players can no longer open it, spin or buy spins. Read on
     * every request, so {@code :update_config} switches it at once.
     */
    public boolean isEnabled() {
        return this.config == null || this.config.getBoolean("wheel.enabled", true);
    }

    private void loadPrizes() {
        List<WheelPrize> loaded = new ArrayList<>();
        int weight = 0;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT * FROM wheel_prizes WHERE enabled = 1 ORDER BY sort_order ASC, id ASC");
                ResultSet set = statement.executeQuery()) {
            while (set.next()) {
                WheelPrize prize = new WheelPrize(set);
                loaded.add(prize);
                weight += prize.weight;
            }
        } catch (SQLException e) {
            // The prizes already loaded stay in use rather than an empty wheel.
            LOGGER.error("Failed to load fortune wheel prizes", e);
            return;
        }

        this.prizeTable = new PrizeTable(Collections.unmodifiableList(loaded), weight);
    }

    public List<WheelPrize> getPrizes() {
        return this.prizeTable.prizes();
    }

    public int getSpinCost() {
        return this.spinCost;
    }

    public int getSpinCostType() {
        return this.spinCostType;
    }

    private int today() {
        return Emulator.getIntUnixTimestamp() / SECONDS_PER_DAY;
    }

    private Object lockFor(int userId) {
        return this.userLocks.computeIfAbsent(userId, _ -> new Object());
    }

    /** Drops what is kept for a user who logged out; the state is read again from the database on the next visit. */
    public void forgetUser(int userId) {
        synchronized (this.lockFor(userId)) {
            this.lastSpinAt.remove(userId);
            this.userStateCache.remove(userId);
        }
        this.userLocks.remove(userId);
    }

    public WheelUserState getUserState(int userId) {
        synchronized (this.lockFor(userId)) {
            return this.getUserStateLocked(userId);
        }
    }

    private WheelUserState getUserStateLocked(int userId) {
        int today = this.today();
        WheelUserState cached = this.userStateCache.get(userId);

        if (cached != null) {
            if (cached.lastReset != today) {
                cached.freeSpins = this.freeSpinsPerDay;
                cached.lastReset = today;
                this.persistUserState(userId, cached);
            }
            return cached;
        }

        WheelUserState state = new WheelUserState();
        boolean exists = false;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT free_spins, extra_spins, last_reset FROM wheel_user_state WHERE user_id = ?")) {
            statement.setInt(1, userId);
            try (ResultSet set = statement.executeQuery()) {
                if (set.next()) {
                    state.freeSpins = set.getInt("free_spins");
                    state.extraSpins = set.getInt("extra_spins");
                    state.lastReset = set.getInt("last_reset");
                    exists = true;
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to read wheel state for user {}", userId, e);
            // A read that failed is not a new player: writing a fresh row here wiped the bought spins and handed out
            // a new day's free spins. Until the row can be read the player has no spins, and nothing is stored.
            WheelUserState unread = new WheelUserState();
            unread.lastReset = today;
            unread.unread = true;
            return unread;
        }

        if (!exists) {
            state.freeSpins = this.freeSpinsPerDay;
            state.extraSpins = 0;
            state.lastReset = today;
            this.persistUserState(userId, state);
        } else if (state.lastReset != today) {
            state.freeSpins = this.freeSpinsPerDay;
            state.lastReset = today;
            this.persistUserState(userId, state);
        }

        this.userStateCache.put(userId, state);
        return state;
    }

    /** Writes a user's spins; false when the database refused, so a caller can undo what it was about to spend. */
    boolean persistUserState(int userId, WheelUserState state) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO wheel_user_state (user_id, free_spins, extra_spins, last_reset) VALUES (?, ?, ?, ?) "
                                + "ON DUPLICATE KEY UPDATE free_spins = VALUES(free_spins), extra_spins = VALUES(extra_spins), last_reset = VALUES(last_reset)")) {
            statement.setInt(1, userId);
            statement.setInt(2, state.freeSpins);
            statement.setInt(3, state.extraSpins);
            statement.setInt(4, state.lastReset);
            statement.executeUpdate();
            return true;
        } catch (SQLException e) {
            LOGGER.error("Failed to persist wheel state for user {}", userId, e);
            return false;
        }
    }

    public WheelPrize spin(User user) {
        synchronized (this.lockFor(user.getUserInfo().getId())) {
            return this.spinLocked(user);
        }
    }

    private WheelPrize spinLocked(User user) {
        int userId = user.getUserInfo().getId();
        long now = System.currentTimeMillis();
        Long last = this.lastSpinAt.get(userId);
        if (last != null && (now - last) < MIN_SPIN_INTERVAL_MS) return null;
        this.lastSpinAt.put(userId, now);

        WheelUserState state = this.getUserState(userId);

        boolean usedFree;
        if (state.freeSpins > 0) {
            state.freeSpins--;
            usedFree = true;
        } else if (state.extraSpins > 0) {
            state.extraSpins--;
            usedFree = false;
        } else {
            return null;
        }

        WheelPrize prize = this.pickWeighted();
        if (prize == null) {
            if (usedFree) state.freeSpins++;
            else state.extraSpins++;
            return null;
        }

        // The spent spin is stored before the prize is handed out: a write that failed used to pay the prize and
        // give the spin back on the next load.
        if (!this.persistUserState(userId, state)) {
            if (usedFree) state.freeSpins++;
            else state.extraSpins++;
            return null;
        }

        this.giveReward(user, prize, state);
        this.persistUserState(userId, state);
        this.recordWin(user, prize);

        return prize;
    }

    private WheelPrize pickWeighted() {
        PrizeTable table = this.prizeTable;
        if (table.prizes().isEmpty() || table.totalWeight() <= 0) return null;

        int roll = ThreadLocalRandom.current().nextInt(table.totalWeight());
        int acc = 0;
        for (WheelPrize prize : table.prizes()) {
            acc += prize.weight;
            if (roll < acc) return prize;
        }
        return table.prizes().get(table.prizes().size() - 1);
    }

    private void giveReward(User user, WheelPrize prize, WheelUserState state) {
        int amount = Math.max(0, Math.min(prize.amount, MAX_PRIZE_AMOUNT));

        switch (prize.type) {
            case "credits":
                if (amount > 0) user.giveCredits(amount);
                break;
            case "points":
                if (amount > 0) user.givePoints(prize.pointsType, amount);
                break;
            case "spin":
                int room = Math.max(0, MAX_EXTRA_SPINS - state.extraSpins);
                state.extraSpins += Math.min(amount, room);
                break;
            case "item":
                this.giveItem(user, prize, Math.min(amount, MAX_ITEM_QUANTITY));
                break;
            case "badge":
                if (prize.value != null && !prize.value.isEmpty()) {
                    user.addBadge(prize.value, "Fortune Wheel");
                }
                break;
            case "nothing":
            default:
                break;
        }
    }

    private void giveItem(User user, WheelPrize prize, int quantity) {
        if (quantity <= 0 || prize.value == null) return;

        int baseId;
        try {
            baseId = Integer.parseInt(prize.value.trim());
        } catch (NumberFormatException _) {
            return;
        }

        Item base = Emulator.getGameEnvironment().getItemManager().getItem(baseId);
        if (base == null) return;

        Set<UserItem> items = new HashSet<>();
        for (int i = 0; i < quantity; i++) {
            UserItem item = Emulator.getGameEnvironment()
                    .getItemManager()
                    .createItem(user.getUserInfo().getId(), base, 0, 0, "");
            if (item != null) items.add(item);
        }

        if (!items.isEmpty()) {
            user.addFurniture(items);
        }
    }

    private void recordWin(User user, WheelPrize prize) {
        WheelRecentWin win = new WheelRecentWin(
                user.getUserInfo().getUsername(), user.getUserInfo().getLook(), prize.label);

        this.recentWinsCache.addFirst(win);
        while (this.recentWinsCache.size() > RECENT_KEEP) {
            this.recentWinsCache.remove(this.recentWinsCache.size() - 1);
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO wheel_recent_wins (user_id, username, look, prize_label, won_at) VALUES (?, ?, ?, ?, ?)")) {
                statement.setInt(1, user.getUserInfo().getId());
                statement.setString(2, user.getUserInfo().getUsername());
                statement.setString(3, user.getUserInfo().getLook());
                statement.setString(4, prize.label);
                statement.setInt(5, Emulator.getIntUnixTimestamp());
                statement.executeUpdate();
            }

            try (PreparedStatement trim = connection.prepareStatement(
                    "DELETE FROM wheel_recent_wins WHERE id < (SELECT id FROM (SELECT id FROM wheel_recent_wins ORDER BY id DESC LIMIT 1 OFFSET ?) t)")) {
                trim.setInt(1, RECENT_KEEP - 1);
                trim.executeUpdate();
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to record wheel win", e);
        }
    }

    public List<WheelRecentWin> getRecentWins(int limit) {
        if (limit <= 0) return new ArrayList<>();
        int size = this.recentWinsCache.size();
        if (size == 0) return new ArrayList<>();
        int take = Math.min(limit, size);
        return new ArrayList<>(this.recentWinsCache.subList(0, take));
    }

    private void loadRecentWins() {
        this.recentWinsCache.clear();
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT username, look, prize_label FROM wheel_recent_wins ORDER BY id DESC LIMIT ?")) {
            statement.setInt(1, RECENT_KEEP);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    this.recentWinsCache.add(new WheelRecentWin(
                            set.getString("username"), set.getString("look"), set.getString("prize_label")));
                }
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to load wheel recent wins", e);
        }
    }

    public boolean buySpin(User user) {
        synchronized (this.lockFor(user.getUserInfo().getId())) {
            return this.buySpinLocked(user);
        }
    }

    private boolean buySpinLocked(User user) {
        if (this.spinCost <= 0) return false;

        int userId = user.getUserInfo().getId();
        WheelUserState state = this.getUserState(userId);
        if (state.unread || state.extraSpins >= MAX_EXTRA_SPINS) return false;

        // The spin is granted only for a payment that went through: the void give* calls did not say when a plugin
        // or the ledger refused the debit, and the spin was added anyway.
        if (this.spinCost > 0) {
            if (this.spinCostType == -1) {
                if (user.getUserInfo().getCredits() < this.spinCost) return false;
                if (!user.tryTakeCredits(this.spinCost)) return false;
            } else {
                if (user.getUserInfo().getCurrencyAmount(this.spinCostType) < this.spinCost) return false;
                if (!user.tryTakePoints(this.spinCostType, this.spinCost)) return false;
            }
        }

        state.extraSpins++;
        this.persistUserState(userId, state);
        return true;
    }

    /**
     * Gives a user extra spins, as a "spin" prize or a purchase does, online or offline (an RCON / CMS reward). The
     * extra spins stop at {@link #MAX_EXTRA_SPINS}. A state held in memory takes the spins and is saved; otherwise the
     * stored row is raised in the database without loading the user, so a grant to an offline user keeps nothing in
     * memory and a row that could not be read is never overwritten. False when nothing was written.
     */
    public boolean giveExtraSpins(int userId, int amount) {
        if (userId <= 0 || amount <= 0) return false;

        synchronized (this.lockFor(userId)) {
            WheelUserState cached = this.userStateCache.get(userId);
            if (cached == null) {
                return this.addStoredExtraSpins(userId, amount);
            }

            // Read through getUserState so a new day's free spins are set before the row is written.
            WheelUserState state = this.getUserStateLocked(userId);
            int given = Math.min(amount, Math.max(0, MAX_EXTRA_SPINS - state.extraSpins));
            state.extraSpins += given;
            if (!this.persistUserState(userId, state)) {
                state.extraSpins -= given;
                return false;
            }
            return true;
        }
    }

    /** Adds extra spins to the stored row (a new row starts with today's free spins), capped at the most. */
    boolean addStoredExtraSpins(int userId, int amount) {
        try {
            SqlQueries.update(
                    "INSERT INTO wheel_user_state (user_id, free_spins, extra_spins, last_reset) VALUES (?, ?, ?, ?) "
                            + "ON DUPLICATE KEY UPDATE extra_spins = LEAST(extra_spins + VALUES(extra_spins), GREATEST(extra_spins, ?))",
                    userId,
                    this.freeSpinsPerDay,
                    Math.min(amount, MAX_EXTRA_SPINS),
                    this.today(),
                    MAX_EXTRA_SPINS);
            return true;
        } catch (RuntimeException e) {
            LOGGER.error("Failed to give wheel spins to user {}", userId, e);
            return false;
        }
    }

    /**
     * Persists a single prize. An {@code id <= 0} inserts a brand-new prize and
     * returns its generated id; a positive id updates the existing row (and
     * re-enables it, so a previously soft-deleted prize can be brought back).
     * {@code sortOrder} reflects the prize's position in the editor so the
     * wheel layout matches what the admin sees. Returns the effective row id,
     * or {@code 0} if the write failed.
     */
    public int savePrize(
            int id, String type, String value, int amount, int pointsType, int weight, String label, int sortOrder) {
        String safeType = (type != null && VALID_PRIZE_TYPES.contains(type)) ? type : "nothing";
        String safeValue = truncate(value, MAX_STRING_LEN);
        String safeLabel = truncate(label, MAX_STRING_LEN);
        int safeAmount = clamp(amount, 0, MAX_PRIZE_AMOUNT);
        int safeWeight = clamp(weight, 0, MAX_WEIGHT);
        int safeSort = clamp(sortOrder, 0, MAX_PRIZES_PER_SAVE);

        if (id > 0) {
            try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                    PreparedStatement statement = connection.prepareStatement(
                            "UPDATE wheel_prizes SET type = ?, value = ?, amount = ?, points_type = ?, weight = ?, label = ?, sort_order = ?, enabled = 1 WHERE id = ?")) {
                statement.setString(1, safeType);
                statement.setString(2, safeValue);
                statement.setInt(3, safeAmount);
                statement.setInt(4, pointsType);
                statement.setInt(5, safeWeight);
                statement.setString(6, safeLabel);
                statement.setInt(7, safeSort);
                statement.setInt(8, id);
                statement.executeUpdate();
                return id;
            } catch (SQLException e) {
                LOGGER.error("Failed to save wheel prize {}", id, e);
                return 0;
            }
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO wheel_prizes (type, value, amount, points_type, weight, label, enabled, sort_order) VALUES (?, ?, ?, ?, ?, ?, 1, ?)",
                        Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, safeType);
            statement.setString(2, safeValue);
            statement.setInt(3, safeAmount);
            statement.setInt(4, pointsType);
            statement.setInt(5, safeWeight);
            statement.setString(6, safeLabel);
            statement.setInt(7, safeSort);
            statement.executeUpdate();

            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
        } catch (SQLException e) {
            LOGGER.error("Failed to insert wheel prize", e);
        }
        return 0;
    }

    /**
     * Soft-deletes every enabled prize whose id is not in {@code keptIds} by
     * setting {@code enabled = 0}. This is intentionally non-destructive: rows
     * stay in the table (so historical references and re-enabling remain
     * possible) but {@link #loadPrizes()} only ever loads {@code enabled = 1}.
     * An empty set disables all prizes.
     */
    public void disablePrizesNotIn(Set<Integer> keptIds) {
        if (keptIds == null) return;

        StringBuilder sql = new StringBuilder("UPDATE wheel_prizes SET enabled = 0 WHERE enabled = 1");
        if (!keptIds.isEmpty()) {
            StringJoiner ids = new StringJoiner(",", " AND id NOT IN (", ")");
            for (Integer keptId : keptIds) {
                ids.add(Integer.toString(keptId));
            }
            sql.append(ids);
        }

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(sql.toString())) {
            statement.executeUpdate();
        } catch (SQLException e) {
            LOGGER.error("Failed to disable removed wheel prizes", e);
        }
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) return min;
        if (value > max) return max;
        return value;
    }
}
