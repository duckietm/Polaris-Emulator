package polaris.hotel.quests;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.hotel.users.User;

/**
 * Hands out the rewards of quests, daily tasks and reward tracks so that a crash cannot lose one. The reward is stored in
 * the transaction that stores its completion or claim, and its row is removed once it is given. What is left behind is
 * given at the player's next login.
 *
 * <p>None is given twice: a currency carries a ledger operation id, a badge or Habbicon the player has is kept as it is,
 * and a furni, bot or pet is created in the transaction that removes its row.
 */
final class PendingRewardStore {
    private static final Logger LOGGER = LoggerFactory.getLogger(PendingRewardStore.class);

    /** After this many logins without success a reward is left for the staff to look at. */
    static final int MAX_ATTEMPTS = 10;

    /** Stores what belongs with the rewards, on the same connection; false when there is nothing to store. */
    @FunctionalInterface
    interface Write {
        boolean on(Connection connection) throws SQLException;
    }

    private final DataSource dataSource;
    private final PendingRewardDelivery delivery;

    PendingRewardStore(DataSource dataSource, PendingRewardDelivery delivery) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.delivery = Objects.requireNonNull(delivery, "delivery");
    }

    /** The store on the hotel's database, or null before there is one. */
    static PendingRewardStore ofHotel() {
        return WiredPlatform.database() == null
                ? null
                : new PendingRewardStore(WiredPlatform.database().getDataSource(), new PendingRewardDelivery());
    }

    /** Stores {@code write} and the rewards together or not at all; false when {@code write} stored nothing. */
    boolean store(Write write, List<PendingReward> rewards, int now) throws SQLException {
        return this.inTransaction(connection -> {
            if (!write.on(connection)) {
                return false;
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "INSERT INTO users_pending_rewards (operation_id, user_id, reward_type, reward_extra,"
                            + " reward_amount, created_at) VALUES (?, ?, ?, ?, ?, ?)")) {
                for (PendingReward reward : rewards) {
                    if (!reward.givesSomething()) {
                        continue;
                    }
                    statement.setString(1, reward.operationId());
                    statement.setInt(2, reward.userId());
                    statement.setString(3, reward.type());
                    statement.setString(4, reward.extra());
                    statement.setInt(5, reward.amount());
                    statement.setInt(6, now);
                    statement.executeUpdate();
                }
            }
            return true;
        });
    }

    /** Gives stored rewards to the player; one that fails stays stored for the next login. */
    void deliver(User user, List<PendingReward> rewards) {
        for (PendingReward reward : rewards) {
            if (!reward.givesSomething()) {
                continue;
            }
            try {
                if (!this.deliver(user, reward)) {
                    this.countAttempt(reward);
                }
            } catch (SQLException | RuntimeException exception) {
                LOGGER.error("Reward {} is not given yet, it is tried again at login", reward.operationId(), exception);
                this.countAttempt(reward);
            }
        }
    }

    /** Gives the rewards an earlier session left behind. */
    void deliverLeftovers(User user) {
        List<PendingReward> leftovers;
        try {
            leftovers = this.read(user.getUserInfo().getId());
        } catch (SQLException exception) {
            LOGGER.error(
                    "Could not read the pending rewards of user {}",
                    user.getUserInfo().getId(),
                    exception);
            return;
        }
        if (!leftovers.isEmpty()) {
            LOGGER.info(
                    "Giving {} pending reward(s) to user {}",
                    leftovers.size(),
                    user.getUserInfo().getId());
            this.deliver(user, leftovers);
        }
    }

    List<PendingReward> read(int userId) throws SQLException {
        List<PendingReward> rewards = new ArrayList<>();
        try (Connection connection = this.dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT operation_id, reward_type, reward_extra, reward_amount FROM users_pending_rewards"
                                + " WHERE user_id = ? AND attempts < ? ORDER BY created_at, operation_id")) {
            statement.setInt(1, userId);
            statement.setInt(2, MAX_ATTEMPTS);
            try (ResultSet set = statement.executeQuery()) {
                while (set.next()) {
                    rewards.add(new PendingReward(
                            set.getString("operation_id"),
                            userId,
                            set.getString("reward_type"),
                            set.getString("reward_extra"),
                            set.getInt("reward_amount")));
                }
            }
        }
        return rewards;
    }

    /** True when the reward is given, now or before. */
    private boolean deliver(User user, PendingReward reward) throws SQLException {
        if (!this.delivery.createsRows(reward)) {
            if (!this.delivery.give(user, reward)) {
                return false;
            }
            this.inTransaction(connection -> remove(connection, reward));
            return true;
        }
        Runnable[] announce = new Runnable[1];
        boolean[] gone = new boolean[1];
        this.inTransaction(connection -> {
            if (!remove(connection, reward)) {
                gone[0] = true;
                return false;
            }
            announce[0] = this.delivery.create(connection, user, reward);
            return announce[0] != null;
        });
        if (announce[0] == null) {
            return gone[0];
        }
        try {
            announce[0].run();
        } catch (RuntimeException exception) {
            LOGGER.error("Reward {} was given, but the player was not told", reward.operationId(), exception);
        }
        return true;
    }

    private static boolean remove(Connection connection, PendingReward reward) throws SQLException {
        try (PreparedStatement statement =
                connection.prepareStatement("DELETE FROM users_pending_rewards WHERE operation_id = ?")) {
            statement.setString(1, reward.operationId());
            return statement.executeUpdate() == 1;
        }
    }

    private void countAttempt(PendingReward reward) {
        try (Connection connection = this.dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE users_pending_rewards SET attempts = attempts + 1 WHERE operation_id = ?")) {
            statement.setString(1, reward.operationId());
            statement.executeUpdate();
        } catch (SQLException exception) {
            LOGGER.error("Could not count the attempt of reward {}", reward.operationId(), exception);
        }
    }

    /** Commits when {@code work} returns true, and rolls back when it returns false or throws. */
    private boolean inTransaction(Write work) throws SQLException {
        try (Connection connection = this.dataSource.getConnection()) {
            connection.setAutoCommit(false);
            try {
                boolean done = work.on(connection);
                if (done) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                return done;
            } catch (SQLException | RuntimeException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }
}
