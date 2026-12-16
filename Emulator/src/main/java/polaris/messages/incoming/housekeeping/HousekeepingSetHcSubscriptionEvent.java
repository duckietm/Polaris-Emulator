package polaris.messages.incoming.housekeeping;

import java.util.function.BooleanSupplier;
import polaris.Emulator;
import polaris.hotel.GameEnvironment;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserManager;
import polaris.hotel.users.UserStats;
import polaris.hotel.users.subscriptions.Subscription;

/**
 * Extend a user's HC by `days`, online or offline: the days are added to the club subscription (or start one).
 * Days==0 ends the active subscription now.
 */
public class HousekeepingSetHcSubscriptionEvent extends HousekeepingHandler {
    @Override
    protected String requiredPermission() {
        return HousekeepingAreas.ECONOMY;
    }

    public static final String ACTION_KEY = "user.set_hc";
    private static final int SECONDS_IN_DAY = 24 * 3600;

    @Override
    public int getRatelimit() {
        return 1000;
    }

    @Override
    public void handle() throws Exception {
        if (!this.allowed()) {
            return;
        }

        int userId = this.packet.readInt();
        int days = this.packet.readInt();

        this.reply(
                ACTION_KEY,
                setHc(
                        this.operator(),
                        userId,
                        days,
                        () -> HousekeepingTargetRankGuard.canTargetUser(this.client.getUser(), userId)));
    }

    /**
     * Adds {@code days} of HC to a user, online or not; 0 days ends the subscription now.
     *
     * @param mayTarget the operator's rank guard on the target
     */
    public static HousekeepingResult setHc(
            HousekeepingOperator operator, int userId, int days, BooleanSupplier mayTarget) {
        if (userId <= 0 || days < 0) {
            return HousekeepingResult.fail("housekeeping.error.invalid_input");
        }

        if (!mayTarget.getAsBoolean()) {
            return HousekeepingResult.fail("housekeeping.error.rank_too_high");
        }

        // Club status lives in the user's subscriptions; the old users_settings column is read by nothing, so a grant
        // written only there (every offline user) did nothing while it said it worked.
        GameEnvironment environment = Emulator.getGameEnvironment();
        User online = environment.getUserManager().getUser(userId);
        UserInfo info = online != null ? online.getUserInfo() : UserManager.getOfflineUserInfo(userId);

        if (info == null || info.getUserStats() == null) {
            return HousekeepingResult.fail("housekeeping.error.user_not_found");
        }

        UserStats stats = info.getUserStats();
        int extension = (int) Math.min((long) days * SECONDS_IN_DAY, Integer.MAX_VALUE);

        if (days == 0) {
            stats.removeSubscription(Subscription.CLUB, -1);
        } else {
            stats.createSubscription(Subscription.CLUB, extension);
        }

        int newExpire = stats.getClubExpireTimestamp();

        polaris.hotel.modtool.HousekeepingAuditLog.log(
                operator.id(),
                operator.name(),
                ACTION_KEY,
                userId,
                "days=" + days + " expire=" + newExpire,
                operator.ip());
        return HousekeepingResult.ok(userId);
    }
}
