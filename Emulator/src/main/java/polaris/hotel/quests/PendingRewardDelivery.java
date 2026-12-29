package polaris.hotel.quests;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import polaris.WiredPlatform;
import polaris.hotel.bots.Bot;
import polaris.hotel.items.Item;
import polaris.hotel.pets.Pet;
import polaris.hotel.users.User;
import polaris.hotel.users.UserItem;

/** How {@link PendingRewardStore} gives each kind of reward. */
class PendingRewardDelivery {
    private static final Logger LOGGER = LoggerFactory.getLogger(PendingRewardDelivery.class);

    /** Whether giving the reward creates rows that would be doubled by a second try. */
    boolean createsRows(PendingReward reward) {
        return switch (reward.type()) {
            case QuestRewards.TYPE_FURNI, QuestRewards.TYPE_BOT, QuestRewards.TYPE_PET -> true;
            default -> false;
        };
    }

    /** Gives a reward that can be given again without doubling it; false when it was not given. */
    boolean give(User user, PendingReward reward) {
        return switch (reward.type()) {
            case PendingReward.TYPE_POINTS -> this.givePoints(user, reward);
            case QuestRewards.TYPE_BADGE -> {
                QuestRewards.grantBadge(user, reward.extra());
                yield user.getInventory().getBadgesComponent().hasBadge(reward.extra());
            }
            case QuestRewards.TYPE_HABBICON -> {
                QuestRewards.grantHabbicon(user, reward.extra());
                yield true;
            }
            default -> {
                LOGGER.warn("Unknown reward type {} of {}", reward.type(), reward.operationId());
                yield false;
            }
        };
    }

    private boolean givePoints(User user, PendingReward reward) {
        int pointsType = reward.pointsType();
        return pointsType == Quest.REWARD_CREDITS
                ? user.applyCredits(reward.amount(), QuestRewards.REASON, reward.operationId(), reward.userId())
                : user.applyPoints(
                        pointsType, reward.amount(), QuestRewards.REASON, reward.operationId(), reward.userId());
    }

    /**
     * Creates a furni, bot or pet on the caller's connection. Returns what puts it in the player's inventory once the
     * transaction is committed, or null when the hotel cannot make it.
     */
    Runnable create(Connection connection, User user, PendingReward reward) throws SQLException {
        return switch (reward.type()) {
            case QuestRewards.TYPE_FURNI -> this.furni(connection, user, reward);
            case QuestRewards.TYPE_BOT -> this.bot(connection, user, reward);
            default -> this.pet(connection, user, reward);
        };
    }

    private Runnable furni(Connection connection, User user, PendingReward reward) throws SQLException {
        var items = WiredPlatform.gameEnvironment().getItemManager();
        Item definition = items.getItem(reward.extra());
        if (definition == null) {
            LOGGER.warn("Reward furni {} of {} does not exist", reward.extra(), reward.operationId());
            return null;
        }
        int copies = Math.clamp(reward.amount(), 1, QuestRewards.MAX_FURNI_PER_PRIZE);
        List<UserItem> created = new ArrayList<>(copies);
        for (int i = 0; i < copies; i++) {
            UserItem item = items.createItem(connection, reward.userId(), definition, 0, 0, "");
            if (item == null) {
                return null;
            }
            created.add(item);
        }
        return () -> QuestRewards.announceFurni(user, created);
    }

    private Runnable bot(Connection connection, User user, PendingReward reward) throws SQLException {
        CompanionPrize.Bot prize = CompanionPrize.bot(reward.extra());
        if (prize == null) {
            LOGGER.warn("Reward bot of {} has no figure: {}", reward.operationId(), reward.extra());
            return null;
        }
        Bot bot = WiredPlatform.gameEnvironment()
                .getBotManager()
                .createBot(connection, prize.data(), prize.type(), reward.userId());
        return bot == null ? null : () -> QuestRewards.announceBot(user, bot);
    }

    private Runnable pet(Connection connection, User user, PendingReward reward) throws SQLException {
        CompanionPrize.Pet prize = CompanionPrize.pet(reward.extra());
        if (prize == null) {
            LOGGER.warn("Reward pet of {} cannot be read: {}", reward.operationId(), reward.extra());
            return null;
        }
        Item box = prize.name() == null ? QuestRewards.petPackageOf(prize) : null;
        if (box != null) {
            UserItem item = WiredPlatform.gameEnvironment()
                    .getItemManager()
                    .createItem(connection, reward.userId(), box, 0, 0, prize.figure());
            return item == null ? null : () -> QuestRewards.announceFurni(user, List.of(item));
        }
        if (!WiredPlatform.gameEnvironment().getPetManager().hasPetData(prize.type())) {
            LOGGER.warn("Reward pet type {} of {} does not exist", prize.type(), reward.operationId());
            return null;
        }
        Pet pet = new Pet(prize.type(), prize.race(), prize.color(), prize.nameOrDefault(), reward.userId());
        pet.needsUpdate = true;
        pet.save(connection);
        return () -> QuestRewards.announcePet(user, pet);
    }
}
