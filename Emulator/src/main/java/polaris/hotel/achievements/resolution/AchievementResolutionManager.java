package polaris.hotel.achievements.resolution;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.Emulator;
import polaris.database.SqlQueries;
import polaris.hotel.GameEnvironment;
import polaris.hotel.achievements.Achievement;
import polaris.hotel.achievements.AchievementLevel;
import polaris.hotel.items.Item;
import polaris.hotel.items.interactions.InteractionAchievementResolution;
import polaris.hotel.rooms.Room;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;
import polaris.messages.outgoing.events.resolution.NewYearResolutionCompletedComposer;

/**
 * New Year resolutions: the owner of a resolution furni picks one of their own achievements and
 * promises to reach its next level before the clock runs out. The promise lives on the furni, one
 * row per piece of furniture, so it survives a restart and two furni can hold two promises.
 *
 * <p>Only achievements the owner has already started are offered, because the window shows the level
 * they are on next to the level they would have to reach. A single final instance keeps the class
 * free of mutable statics, like the other managers.
 */
public class AchievementResolutionManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(AchievementResolutionManager.class);

    private static final int DAY_SECONDS = 86400;

    private static final AchievementResolutionManager INSTANCE = new AchievementResolutionManager();

    private AchievementResolutionManager() {}

    public static AchievementResolutionManager getInstance() {
        return INSTANCE;
    }

    /** How long a promise lasts once it is made. */
    public int durationSeconds() {
        return Math.max(1, Emulator.getConfig().getInt("hotel.resolution.days", 7)) * DAY_SECONDS;
    }

    public String badgeCode(Achievement achievement, int level) {
        return achievement.badgeCode(level);
    }

    /**
     * The achievements the owner may promise: the ones they have already started. An achievement
     * whose levels are all done cannot be promised, and neither can one they already promised on
     * another furni that is still open.
     */
    public List<AchievementResolutionCandidate> candidates(User user) {
        List<AchievementResolutionCandidate> candidates = new ArrayList<>();

        if (user == null) return candidates;

        Set<Integer> promised = this.openPromises(user.getUserInfo().getId());

        for (Map.Entry<Achievement, Integer> entry :
                user.getUserStats().getAchievementProgress().entrySet()) {
            Achievement achievement = entry.getKey();

            if (achievement == null) continue;

            AchievementLevel current = achievement.getLevelForProgress(entry.getValue());
            int level = current == null ? 0 : current.level;
            AchievementLevel next = achievement.getNextLevel(level);

            int state = AchievementResolutionCandidate.ENABLED;

            if (next == null) {
                state = AchievementResolutionCandidate.ALL_LEVELS_DONE;
            } else if (promised.contains(achievement.id)) {
                state = AchievementResolutionCandidate.ALREADY_PROMISED;
            }

            int required = next == null ? level : next.level;

            candidates.add(new AchievementResolutionCandidate(
                    achievement.id, level, this.badgeCode(achievement, required), required, state));
        }

        return candidates;
    }

    private Set<Integer> openPromises(int userId) {
        Set<Integer> promised = new HashSet<>();

        this.clearLostPromises(userId);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT achievement_id FROM achievement_resolutions WHERE user_id = ? AND completed_at = 0"
                                + " AND ends_at > ?")) {
            statement.setInt(1, userId);
            statement.setInt(2, (int) Instant.now().getEpochSecond());

            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    promised.add(set.getInt("achievement_id"));
                }
            }
        } catch (SQLException exception) {
            LOGGER.error("Caught SQL exception", exception);
        }

        return promised;
    }

    /**
     * Drops the promises of statues the user no longer has: the furni was deleted, or changed owner while no server
     * object held it. They used to keep their achievement taken for good.
     */
    private void clearLostPromises(int userId) {
        try {
            SqlQueries.update(
                    "DELETE r FROM achievement_resolutions r LEFT JOIN items i ON i.id = r.item_id"
                            + " WHERE r.user_id = ? AND (i.id IS NULL OR i.user_id <> r.user_id)",
                    userId);
        } catch (SqlQueries.DataAccessException exception) {
            LOGGER.error("Unable to clear the lost resolutions of user {}", userId, exception);
        }
    }

    /**
     * The user reached a level: every open promise it keeps is written down at once, so it counts even when the statue
     * is clicked after its time ran out, and the statues in the room and in the inventory show it.
     */
    public void levelReached(User user, Achievement achievement, int level) {
        int userId = user.getUserInfo().getId();
        int now = (int) Instant.now().getEpochSecond();

        try {
            List<Integer> kept = SqlQueries.query(
                    "SELECT item_id FROM achievement_resolutions WHERE user_id = ? AND achievement_id = ?"
                            + " AND completed_at = 0 AND target_level <= ? AND ends_at > ?",
                    row -> row.getInt("item_id"),
                    userId,
                    achievement.id,
                    level,
                    now);

            for (int itemId : kept) {
                this.complete(itemId, now);
                this.showKept(user, this.resolution(itemId), now);
            }
        } catch (SqlQueries.DataAccessException exception) {
            LOGGER.error("Unable to complete the resolutions of user {}", userId, exception);
        }
    }

    private void showKept(User user, AchievementResolution resolution, int now) {
        if (resolution == null || !resolution.completed()) return;

        String ownerName = user.getUserInfo().getUsername();
        Room room = user.getUserInfo().getCurrentRoom();
        UserItem item = room == null ? null : room.getUserItem(resolution.itemId());

        if (item == null) {
            room = null;
            item = user.getInventory().getItemsComponent().getUserItem(resolution.itemId());
        }

        if (item instanceof InteractionAchievementResolution statue) {
            statue.show(room, resolution, ownerName, now);
            user.getClient()
                    .sendResponse(new NewYearResolutionCompletedComposer(
                            statue.getBaseItem().getName(), resolution.badgeCode()));
            return;
        }

        this.showElsewhere(resolution, ownerName, now);
    }

    private record StoredStatue(int baseItemId, int roomId) {}

    /** The statue stands in another room: the loaded furni changes, or else its row. */
    private void showElsewhere(AchievementResolution resolution, String ownerName, int now) {
        StoredStatue stored = SqlQueries.queryOne(
                        "SELECT item_id, room_id FROM items WHERE id = ?",
                        row -> new StoredStatue(row.getInt("item_id"), row.getInt("room_id")),
                        resolution.itemId())
                .orElse(null);
        if (stored == null) return;

        GameEnvironment environment = environment();
        Room room = stored.roomId() <= 0 ? null : environment.getRoomManager().getRoom(stored.roomId());

        if (room != null && room.getUserItem(resolution.itemId()) instanceof InteractionAchievementResolution statue) {
            statue.show(room, resolution, ownerName, now);
            return;
        }

        Item base = environment.getItemManager().getItem(stored.baseItemId());
        if (base == null || base.getInteractionType().getType() != InteractionAchievementResolution.class) return;

        SqlQueries.update(
                "UPDATE items SET extra_data = ? WHERE id = ?",
                ResolutionStatueData.of(resolution, ownerName, now).serialize(),
                resolution.itemId());
    }

    private static GameEnvironment environment() {
        return Emulator.getGameEnvironment();
    }

    /** The promise a furni carries, or null. */
    public AchievementResolution resolution(int itemId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT item_id, user_id, achievement_id, target_level, badge_code, started_at, ends_at,"
                                + " completed_at FROM achievement_resolutions WHERE item_id = ? LIMIT 1")) {
            statement.setInt(1, itemId);

            try (ResultSet set = statement.executeQuery()) {
                if (!set.next()) return null;

                return new AchievementResolution(
                        set.getInt("item_id"),
                        set.getInt("user_id"),
                        set.getInt("achievement_id"),
                        set.getInt("target_level"),
                        set.getString("badge_code"),
                        set.getInt("started_at"),
                        set.getInt("ends_at"),
                        set.getInt("completed_at"));
            }
        } catch (SQLException exception) {
            LOGGER.error("Caught SQL exception", exception);
            return null;
        }
    }

    /** Makes the promise. Returns it, or null when that achievement cannot be promised. */
    public AchievementResolution promise(User user, int itemId, int achievementId) {
        Achievement achievement = environment().getAchievementManager().getAchievement(achievementId);

        if (user == null || achievement == null) return null;

        AchievementResolutionCandidate candidate = this.candidates(user).stream()
                .filter(entry -> entry.achievementId() == achievementId)
                .findFirst()
                .orElse(null);

        if (candidate == null || candidate.state() != AchievementResolutionCandidate.ENABLED) return null;

        int now = Emulator.getIntUnixTimestamp();
        AchievementResolution resolution = new AchievementResolution(
                itemId,
                user.getUserInfo().getId(),
                achievementId,
                candidate.requiredLevel(),
                candidate.badgeCode(),
                now,
                now + this.durationSeconds(),
                0);

        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "REPLACE INTO achievement_resolutions (item_id, user_id, achievement_id, target_level,"
                                + " badge_code, started_at, ends_at, completed_at) VALUES (?, ?, ?, ?, ?, ?, ?, 0)")) {
            statement.setInt(1, resolution.itemId());
            statement.setInt(2, resolution.userId());
            statement.setInt(3, resolution.achievementId());
            statement.setInt(4, resolution.targetLevel());
            statement.setString(5, resolution.badgeCode());
            statement.setInt(6, resolution.startedAt());
            statement.setInt(7, resolution.endsAt());
            statement.execute();
        } catch (SQLException exception) {
            LOGGER.error("Caught SQL exception", exception);
            return null;
        }

        return resolution;
    }

    /** Drops the promise, which is what "re-select achievement" and a run-out clock both do. */
    public void clear(int itemId) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement =
                        connection.prepareStatement("DELETE FROM achievement_resolutions WHERE item_id = ?")) {
            statement.setInt(1, itemId);
            statement.execute();
        } catch (SQLException | RuntimeException exception) {
            LOGGER.error("Caught SQL exception", exception);
        }
    }

    /** Writes down that the promise was kept. */
    public void complete(int itemId, int now) {
        try (Connection connection = Emulator.getDatabase().getDataSource().getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE achievement_resolutions SET completed_at = ? WHERE item_id = ? AND completed_at = 0")) {
            statement.setInt(1, now);
            statement.setInt(2, itemId);
            statement.execute();
        } catch (SQLException exception) {
            LOGGER.error("Caught SQL exception", exception);
        }
    }

    /** Where the owner is on the promised achievement: what they have, and what the level asks for. */
    public int[] progress(User user, AchievementResolution resolution) {
        if (user == null || resolution == null) return new int[] {0, 0};

        Achievement achievement = environment().getAchievementManager().getAchievement(resolution.achievementId());

        if (user == null || achievement == null) return new int[] {0, 0};

        int progress = user.getUserStats().getAchievementProgress(achievement);
        AchievementLevel target = achievement.getNextLevel(resolution.targetLevel() - 1);

        return new int[] {progress, target == null ? progress : target.progress};
    }

    /** True once the owner reached the level they promised. */
    public boolean kept(User user, AchievementResolution resolution) {
        if (user == null || resolution == null) return false;

        Achievement achievement = environment().getAchievementManager().getAchievement(resolution.achievementId());

        if (user == null || achievement == null) return false;

        AchievementLevel current =
                achievement.getLevelForProgress(user.getUserStats().getAchievementProgress(achievement));

        return current != null && current.level >= resolution.targetLevel();
    }
}
