package polaris.hotel.treasurehunt;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.hotel.items.Item;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.inventory.AddUserItemComposer;
import polaris.messages.outgoing.inventory.InventoryRefreshComposer;
import polaris.messages.outgoing.treasurehunt.TreasureHuntFailComposer;
import polaris.messages.outgoing.treasurehunt.TreasureHuntFirstWinnerComposer;
import polaris.messages.outgoing.treasurehunt.TreasureHuntUpdateComposer;

/**
 * The AIR 13 treasure hunt. A hunt is a set of furniture hidden in rooms; the
 * "find" is a click on one of those items ({@code ClickFurniEvent}), exactly
 * like the official client, which has no packet of its own for finding.
 *
 * <p>A find answers with {@code TreasureHuntUpdate} (progress, or the completed
 * flag on the last item) or with {@code TreasureHuntFail} when the player is
 * below the level the hunt asks for. The first player to complete a hunt is
 * announced to everyone online with {@code TreasureHuntFirstWinner}.
 */
public class TreasureHuntManager {

    private static final Logger LOGGER = LoggerFactory.getLogger(TreasureHuntManager.class);

    /** item id -> hunt id, so a click is a map lookup and never a query. */
    private final Map<Integer, Integer> huntByItemId = new ConcurrentHashMap<>();

    private final Map<Integer, TreasureHunt> hunts = new ConcurrentHashMap<>();

    /** hunt ids that already have a winner, so the first-winner packet is sent once. */
    private final Map<Integer, Boolean> hasWinner = new ConcurrentHashMap<>();

    public TreasureHuntManager() {
        long millis = System.currentTimeMillis();
        this.reload();
        LOGGER.info("Treasure Hunt Manager -> Loaded! ({} MS)", System.currentTimeMillis() - millis);
    }

    public synchronized void reload() {
        Map<Integer, TreasureHunt> loadedHunts = new HashMap<>();
        Map<Integer, Integer> loadedItems = new HashMap<>();
        Map<Integer, Boolean> loadedWinners = new HashMap<>();

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            Map<Integer, Integer> stepCounts = new HashMap<>();

            try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT hunt_id, item_id FROM treasure_hunt_items WHERE enabled = 1");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    int huntId = set.getInt("hunt_id");
                    loadedItems.put(set.getInt("item_id"), huntId);
                    stepCounts.merge(huntId, 1, Integer::sum);
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT id, code, required_level, required_level_paying, reward_badge, reward_item_id, reward_points, reward_points_type FROM treasure_hunts WHERE enabled = 1");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    int id = set.getInt("id");
                    loadedHunts.put(
                            id,
                            new TreasureHunt(
                                    id,
                                    value(set.getString("code")),
                                    set.getInt("required_level"),
                                    set.getInt("required_level_paying"),
                                    value(set.getString("reward_badge")),
                                    set.getInt("reward_item_id"),
                                    set.getInt("reward_points"),
                                    set.getInt("reward_points_type"),
                                    stepCounts.getOrDefault(id, 0)));
                }
            }

            try (PreparedStatement statement = connection.prepareStatement(
                            "SELECT DISTINCT hunt_id FROM treasure_hunt_progress WHERE completed = 1");
                    ResultSet set = statement.executeQuery()) {
                while (set.next()) loadedWinners.put(set.getInt("hunt_id"), Boolean.TRUE);
            }
        } catch (SQLException e) {
            LOGGER.warn("Treasure hunts could not be loaded; the feature stays disabled.", e);
            return;
        }

        this.hunts.clear();
        this.hunts.putAll(loadedHunts);
        this.huntByItemId.clear();
        this.huntByItemId.putAll(loadedItems);
        this.hasWinner.clear();
        this.hasWinner.putAll(loadedWinners);
    }

    /** The hunt a piece of furniture belongs to, or null when it hides nothing. */
    public TreasureHunt getHuntForItem(int itemId) {
        Integer huntId = this.huntByItemId.get(itemId);
        return huntId == null ? null : this.hunts.get(huntId);
    }

    public TreasureHunt getHunt(String code) {
        if (code == null || code.isBlank()) return null;

        return this.hunts.values().stream()
                .filter(hunt -> code.equals(hunt.code()))
                .findFirst()
                .orElse(null);
    }

    /**
     * Registers a click on a hidden item. Returns true when the click belonged to
     * a hunt, so the caller knows the click was consumed by the hunt.
     */
    public boolean onItemClicked(User user, int itemId) {
        if (user == null || user.getClient() == null) return false;

        TreasureHunt hunt = this.getHuntForItem(itemId);
        if (hunt == null || hunt.totalSteps() <= 0) return false;

        int level = user.getUserStats().getAchievementScore();
        int required = user.getUserStats().hasActiveClub() ? hunt.requiredLevelPaying() : hunt.requiredLevel();

        if (level < required) {
            user.getClient()
                    .sendResponse(new TreasureHuntFailComposer(
                            hunt.code(), hunt.requiredLevel(), hunt.requiredLevelPaying()));
            return true;
        }

        int userId = user.getUserInfo().getId();
        int stepsCompleted;
        boolean completedNow;

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection()) {
            if (!this.recordFind(connection, hunt.id(), userId, itemId)) {
                // Already found: repeat the current progress, like the official client
                // which keeps showing the same bubble.
                stepsCompleted = this.countFinds(connection, hunt.id(), userId);
                user.getClient()
                        .sendResponse(new TreasureHuntUpdateComposer(
                                hunt.code(), stepsCompleted, hunt.totalSteps(), stepsCompleted >= hunt.totalSteps()));
                return true;
            }

            stepsCompleted = this.countFinds(connection, hunt.id(), userId);
            this.saveSteps(connection, hunt.id(), userId, stepsCompleted);
            // Paid once: only the find that turns the row to completed. A player who had finished found an item added
            // to the hunt later (or two finds landed at once) and was paid the reward again.
            completedNow = stepsCompleted >= hunt.totalSteps()
                    && claimCompletion(connection, hunt.id(), userId, Emulator.getIntUnixTimestamp());
        } catch (SQLException e) {
            LOGGER.error("Could not register a treasure hunt find for user {}", userId, e);
            return true;
        }

        user.getClient()
                .sendResponse(
                        new TreasureHuntUpdateComposer(hunt.code(), stepsCompleted, hunt.totalSteps(), completedNow));

        if (completedNow) {
            this.awardHunt(user, hunt);
            this.announceFirstWinner(user, hunt);
        }

        return true;
    }

    private boolean recordFind(Connection connection, int huntId, int userId, int itemId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT IGNORE INTO treasure_hunt_finds (hunt_id, user_id, item_id, found_at) VALUES (?, ?, ?, ?)")) {
            statement.setInt(1, huntId);
            statement.setInt(2, userId);
            statement.setInt(3, itemId);
            statement.setInt(4, Emulator.getIntUnixTimestamp());
            return statement.executeUpdate() == 1;
        }
    }

    private int countFinds(Connection connection, int huntId, int userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) AS total FROM treasure_hunt_finds WHERE hunt_id = ? AND user_id = ?")) {
            statement.setInt(1, huntId);
            statement.setInt(2, userId);

            try (ResultSet set = statement.executeQuery()) {
                return set.next() ? set.getInt("total") : 0;
            }
        }
    }

    /** The step count; a completed row stays completed. */
    private void saveSteps(Connection connection, int huntId, int userId, int steps) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                INSERT INTO treasure_hunt_progress (hunt_id, user_id, steps_completed, completed, completed_at)
                VALUES (?, ?, ?, 0, 0)
                ON DUPLICATE KEY UPDATE steps_completed = VALUES(steps_completed)
                """)) {
            statement.setInt(1, huntId);
            statement.setInt(2, userId);
            statement.setInt(3, steps);
            statement.executeUpdate();
        }
    }

    /** Marks the hunt completed; true only for the call that changed it, so the reward is paid once. */
    static boolean claimCompletion(Connection connection, int huntId, int userId, int now) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement("""
                UPDATE treasure_hunt_progress
                SET completed = 1, completed_at = IF(completed_at > 0, completed_at, ?)
                WHERE hunt_id = ? AND user_id = ? AND completed = 0
                """)) {
            statement.setInt(1, now);
            statement.setInt(2, huntId);
            statement.setInt(3, userId);
            return statement.executeUpdate() == 1;
        }
    }

    private void awardHunt(User user, TreasureHunt hunt) {
        if (!hunt.rewardBadge().isBlank()) user.addBadge(hunt.rewardBadge(), "Treasure Hunt");

        if (hunt.rewardPoints() > 0) user.givePoints(hunt.rewardPointsType(), hunt.rewardPoints());

        if (hunt.rewardItemId() > 0) {
            Item baseItem = Emulator.getGameEnvironment().getItemManager().getItem(hunt.rewardItemId());

            if (baseItem != null) {
                UserItem reward = Emulator.getGameEnvironment()
                        .getItemManager()
                        .createItem(user.getUserInfo().getId(), baseItem, 0, 0, "");

                if (reward != null) {
                    user.getInventory().getItemsComponent().addItem(reward);
                    user.getClient().sendResponse(new AddUserItemComposer(reward));
                    user.getClient().sendResponse(new InventoryRefreshComposer());
                }
            }
        }
    }

    private void announceFirstWinner(User user, TreasureHunt hunt) {
        if (this.hasWinner.putIfAbsent(hunt.id(), Boolean.TRUE) != null) return;

        TreasureHuntFirstWinnerComposer composer = new TreasureHuntFirstWinnerComposer(
                hunt.code(),
                user.getUserInfo().getId(),
                user.getUserInfo().getUsername(),
                user.getUserInfo().getLook(),
                user.getUserInfo().getGender().name());

        Collection<User> online =
                Emulator.getGameEnvironment().getUserManager().getOnlineUsers().values();

        for (User online0 : online) {
            if (online0 == null || online0.getClient() == null) continue;

            online0.getClient().sendResponse(composer);
        }
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }

    public void dispose() {
        this.hunts.clear();
        this.huntByItemId.clear();
        this.hasWinner.clear();
        LOGGER.info("Treasure Hunt Manager -> Disposed!");
    }
}
