package polaris.hotel.quests;

import java.util.Locale;
import polaris.hotel.users.User;

/**
 * One reward that is earned but not handed out yet, a row of {@code users_pending_rewards}. The amount is final: the
 * double duckets of an HC member are worked out when the reward is earned.
 */
record PendingReward(String operationId, int userId, String type, String extra, int amount) {
    /** A currency, credits included; the extra parameter is its activity point type. */
    static final String TYPE_POINTS = "points";

    PendingReward {
        type = type == null ? "" : type.trim().toLowerCase(Locale.ROOT);
        extra = extra == null ? "" : extra.trim();
    }

    static PendingReward points(String operationId, User user, int pointsType, int amount, boolean clubDuckets) {
        int granted = pointsType == Quest.REWARD_DUCKETS && clubDuckets && amount > 0
                ? QuestRewards.ducketAmount(amount, user.getUserStats().hasActiveClub())
                : amount;
        return new PendingReward(
                operationId, user.getUserInfo().getId(), TYPE_POINTS, Integer.toString(pointsType), granted);
    }

    /** A reward named by its type, as daily tasks and reward tracks store it. */
    static PendingReward typed(
            String operationId, User user, String type, String extra, int amount, boolean clubDuckets) {
        int pointsType = QuestRewards.activityPointTypeOf(type);
        return pointsType == -2
                ? new PendingReward(operationId, user.getUserInfo().getId(), type, extra, amount)
                : points(operationId, user, pointsType, amount, clubDuckets);
    }

    /** Whether there is anything to hand out: a currency of 0 and an empty badge are not stored. */
    boolean givesSomething() {
        return switch (this.type) {
            case "" -> false;
            case TYPE_POINTS -> this.amount > 0;
            case QuestRewards.TYPE_BADGE -> !this.extra.isEmpty();
            default -> true;
        };
    }

    int pointsType() {
        return Integer.parseInt(this.extra);
    }
}
