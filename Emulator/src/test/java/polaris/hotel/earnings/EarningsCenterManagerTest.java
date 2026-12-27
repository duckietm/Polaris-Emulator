package polaris.hotel.earnings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import polaris.hotel.earnings.EarningsCenterManager.ClaimRepository;
import polaris.hotel.earnings.EarningsCenterManager.ConfigSource;
import polaris.hotel.earnings.EarningsCenterManager.RewardApplier;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserStats;

class EarningsCenterManagerTest {
    private static final Clock FIXED_CLOCK = Clock.fixed(Instant.ofEpochSecond(1_800_000_000L), ZoneOffset.UTC);

    @Test
    void disabledFeatureReturnsDisabledEntriesAndRejectsClaims() {
        TestConfig config = new TestConfig().with("earnings.enabled", "0");
        TestClaims claims = new TestClaims();
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, claims, rewards, FIXED_CLOCK);

        List<EarningsEntry> entries = manager.getEntries(null);
        EarningsClaimResult result = manager.claim(null, "daily_gift");

        assertFalse(entries.getFirst().isEnabled());
        assertFalse(entries.getFirst().isClaimable());
        assertEquals(EarningsClaimResult.Status.DISABLED, result.getStatus());
        assertTrue(rewards.granted.isEmpty());
    }

    @Test
    void unknownCategoryIsRejected() {
        EarningsCenterManager manager =
                new EarningsCenterManager(enabledConfig(), new TestClaims(), new TestRewards(), FIXED_CLOCK);

        EarningsClaimResult result = manager.claim(null, "not_real");

        assertEquals(EarningsClaimResult.Status.UNKNOWN_CATEGORY, result.getStatus());
    }

    @Test
    void successfulClaimGrantsConfiguredRewardOnce() {
        TestConfig config = enabledConfig()
                .with("earnings.daily_gift.credits", "25")
                .with("earnings.daily_gift.points", "3")
                .with("earnings.daily_gift.points.type", "7");
        TestClaims claims = new TestClaims();
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, claims, rewards, FIXED_CLOCK);

        EarningsClaimResult first = manager.claim(null, "daily_gift");
        EarningsClaimResult duplicate = manager.claim(null, "daily_gift");

        assertEquals(EarningsClaimResult.Status.SUCCESS, first.getStatus());
        assertEquals(EarningsClaimResult.Status.ALREADY_CLAIMED, duplicate.getStatus());
        assertEquals(2, rewards.granted.size());
        assertEquals(EarningsReward.TYPE_CREDITS, rewards.granted.getFirst().getType());
        assertEquals(25, rewards.granted.getFirst().getAmount());
        assertEquals(EarningsReward.TYPE_POINTS, rewards.granted.get(1).getType());
        assertEquals(7, rewards.granted.get(1).getPointsType());
    }

    @Test
    void categoryWithNoConfiguredRewardIsNotClaimable() {
        EarningsCenterManager manager =
                new EarningsCenterManager(enabledConfig(), new TestClaims(), new TestRewards(), FIXED_CLOCK);

        EarningsClaimResult result = manager.claim(null, "games");

        assertEquals(EarningsClaimResult.Status.NO_REWARD, result.getStatus());
        assertFalse(result.getEntry().isClaimable());
    }

    @Test
    void configurableBadgeItemAndHcRewardsAreIncludedInEntryState() {
        TestConfig config = enabledConfig()
                .with("earnings.bonus_bag.badge", "ACH_Test1")
                .with("earnings.bonus_bag.item_id", "123")
                .with("earnings.bonus_bag.item.quantity", "2")
                .with("earnings.bonus_bag.hc.days", "7");
        EarningsCenterManager manager =
                new EarningsCenterManager(config, new TestClaims(), new TestRewards(), FIXED_CLOCK);

        EarningsEntry entry = manager.getEntries(null).stream()
                .filter(current -> current.getCategory() == EarningsCategory.BONUS_BAG)
                .findFirst()
                .orElseThrow();

        assertTrue(entry.isClaimable());
        assertEquals(3, entry.getRewards().size());
        assertEquals(EarningsReward.TYPE_BADGE, entry.getRewards().getFirst().getType());
        assertEquals("ACH_Test1", entry.getRewards().getFirst().getData());
        assertEquals(EarningsReward.TYPE_ITEM, entry.getRewards().get(1).getType());
        assertEquals("123", entry.getRewards().get(1).getData());
        assertEquals(2, entry.getRewards().get(1).getAmount());
        assertEquals(EarningsReward.TYPE_HC_DAYS, entry.getRewards().get(2).getType());
        assertEquals(7, entry.getRewards().get(2).getAmount());
    }

    @Test
    void failedRewardGrantRetainsClaimToPreventPartialRewardReplay() {
        TestConfig config =
                enabledConfig().with("earnings.daily_gift.credits", "10").with("earnings.daily_gift.points", "5");
        TestClaims claims = new TestClaims();
        List<EarningsReward> partiallyGranted = new ArrayList<>();
        EarningsCenterManager manager = new EarningsCenterManager(
                config,
                claims,
                (_, rewards) -> {
                    partiallyGranted.add(rewards.getFirst());
                    throw new SQLException("grant failed");
                },
                FIXED_CLOCK);

        EarningsClaimResult failed = manager.claim(null, "daily_gift");
        EarningsClaimResult retried =
                new EarningsCenterManager(config, claims, new TestRewards(), FIXED_CLOCK).claim(null, "daily_gift");

        assertEquals(EarningsClaimResult.Status.ERROR, failed.getStatus());
        assertEquals(1, partiallyGranted.size());
        assertEquals(EarningsClaimResult.Status.ALREADY_CLAIMED, retried.getStatus());
    }

    @Test
    void failedClaimMarkerRecordingGrantsNothingAndAllowsRetry() {
        TestConfig config = enabledConfig().with("earnings.daily_gift.credits", "10");
        ClaimRepository throwingClaims = new ClaimRepository() {
            @Override
            public boolean hasClaim(int userId, String category, String periodKey) {
                return false;
            }

            @Override
            public boolean recordClaim(int userId, String category, String periodKey, int claimedAt)
                    throws SQLException {
                throw new SQLException("record failed");
            }
        };
        TestRewards rewards = new TestRewards();

        EarningsClaimResult failed =
                new EarningsCenterManager(config, throwingClaims, rewards, FIXED_CLOCK).claim(null, "daily_gift");

        assertEquals(EarningsClaimResult.Status.ERROR, failed.getStatus());
        assertEquals(0, rewards.granted.size());

        TestClaims claims = new TestClaims();
        EarningsClaimResult retried =
                new EarningsCenterManager(config, claims, new TestRewards(), FIXED_CLOCK).claim(null, "daily_gift");
        assertEquals(EarningsClaimResult.Status.SUCCESS, retried.getStatus());
    }

    @Test
    void nativeMarketplaceRowsUseNativeClaimInsteadOfPeriodicClaimLedger() {
        TestConfig config = enabledConfig().with("earnings.marketplace.native.enabled", "1");
        TestClaims claims = new TestClaims();
        TestNativeIntegration nativeIntegration = new TestNativeIntegration(EarningsCategory.MARKETPLACE)
                .withReward(new EarningsReward(EarningsReward.TYPE_CREDITS, 45, 0));
        EarningsCenterManager manager =
                new EarningsCenterManager(config, claims, new TestRewards(), nativeIntegration, FIXED_CLOCK);

        EarningsEntry entry = manager.getEntries(null).stream()
                .filter(current -> current.getCategory() == EarningsCategory.MARKETPLACE)
                .findFirst()
                .orElseThrow();
        EarningsClaimResult result = manager.claim(null, "marketplace");

        assertTrue(entry.isClaimable());
        assertEquals(45, entry.getRewards().getFirst().getAmount());
        assertEquals(EarningsClaimResult.Status.SUCCESS, result.getStatus());
        assertEquals(1, nativeIntegration.claims);
        assertTrue(claims.claims.isEmpty());
    }

    @Test
    void nativeRowsWithoutAvailableRewardsAreNotClaimable() {
        TestConfig config = enabledConfig().with("earnings.hc_payday.native.enabled", "1");
        TestNativeIntegration nativeIntegration = new TestNativeIntegration(EarningsCategory.HC_PAYDAY);
        EarningsCenterManager manager =
                new EarningsCenterManager(config, new TestClaims(), new TestRewards(), nativeIntegration, FIXED_CLOCK);

        EarningsEntry entry = manager.getEntries(null).stream()
                .filter(current -> current.getCategory() == EarningsCategory.HC_PAYDAY)
                .findFirst()
                .orElseThrow();
        EarningsClaimResult result = manager.claim(null, "hc_payday");

        assertFalse(entry.isClaimable());
        assertEquals(EarningsClaimResult.Status.NO_REWARD, result.getStatus());
        assertEquals(0, nativeIntegration.claims);
    }

    @Test
    void claimAllGrantsClaimableRowsAndSkipsAlreadyClaimedRows() throws SQLException {
        TestConfig config =
                enabledConfig().with("earnings.daily_gift.credits", "10").with("earnings.games.pixels", "4");
        TestClaims claims = new TestClaims();
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, claims, rewards, FIXED_CLOCK);

        claims.recordClaim(0, "daily_gift", String.valueOf(1_800_000_000L / 86400), 1_800_000_000);
        List<EarningsClaimResult> results = manager.claimAll(null);

        assertEquals(
                EarningsClaimResult.Status.ALREADY_CLAIMED, results.getFirst().getStatus());
        assertEquals(EarningsClaimResult.Status.SUCCESS, results.get(1).getStatus());
        assertEquals(1, rewards.granted.size());
        assertEquals(EarningsReward.TYPE_PIXELS, rewards.granted.getFirst().getType());
        assertEquals(4, rewards.granted.getFirst().getAmount());
    }

    @Test
    void everyScoreStepSinceTheLastClaimIsPaidAtOnce() {
        TestConfig config = enabledConfig()
                .with("earnings.achievements.credits", "10")
                .with("earnings.achievements.badge", "ACH_Test1");
        TestClaims claims = new TestClaims();
        claims.recordClaim(7, "achievements", "score:2", 1);
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, claims, rewards, FIXED_CLOCK);
        User user = userWith(550, 0);

        EarningsEntry waiting = achievements(manager, user);
        assertTrue(waiting.isClaimable());
        assertEquals(30, waiting.getRewards().getFirst().getAmount(), "steps 3, 4 and 5");

        assertEquals(
                EarningsClaimResult.Status.SUCCESS,
                manager.claim(user, "achievements").getStatus());
        assertEquals(30, rewards.granted.getFirst().getAmount());
        assertEquals(1, rewards.granted.get(1).getAmount(), "the badge is given once");

        assertEquals(
                EarningsClaimResult.Status.ALREADY_CLAIMED,
                manager.claim(user, "achievements").getStatus());
        assertFalse(achievements(manager, user).isClaimable());
        assertEquals(10, achievements(manager, user).getRewards().getFirst().getAmount(), "the reward of one step");
        assertEquals(2, rewards.granted.size());
    }

    @Test
    void aPlayerWhoNeverClaimedGetsEveryLevelFromTheMinimumOn() {
        TestConfig config = enabledConfig()
                .with("earnings.level_progress.pixels", "5")
                .with("earnings.level_progress.min_level", "2");
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, new TestClaims(), rewards, FIXED_CLOCK);

        assertEquals(
                EarningsClaimResult.Status.NO_REWARD,
                manager.claim(userWith(0, 1), "level_progress").getStatus());
        assertEquals(
                EarningsClaimResult.Status.SUCCESS,
                manager.claim(userWith(0, 4), "level_progress").getStatus());
        assertEquals(15, rewards.granted.getFirst().getAmount(), "levels 2, 3 and 4");
    }

    @Test
    void theStepsPaidAtOnceCanBeLimited() {
        TestConfig config = enabledConfig()
                .with("earnings.achievements.credits", "10")
                .with("earnings.achievements.steps.max", "1");
        TestRewards rewards = new TestRewards();
        EarningsCenterManager manager = new EarningsCenterManager(config, new TestClaims(), rewards, FIXED_CLOCK);

        manager.claim(userWith(950, 0), "achievements");
        assertEquals(10, rewards.granted.getFirst().getAmount());
        assertEquals(
                EarningsClaimResult.Status.ALREADY_CLAIMED,
                manager.claim(userWith(950, 0), "achievements").getStatus());
    }

    private static EarningsEntry achievements(EarningsCenterManager manager, User user) {
        return manager.getEntries(user).stream()
                .filter(entry -> entry.getCategory() == EarningsCategory.ACHIEVEMENTS)
                .findFirst()
                .orElseThrow();
    }

    private static User userWith(int score, int level) {
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(7);
        UserStats stats = mock(UserStats.class);
        when(stats.getAchievementScore()).thenReturn(score);
        stats.citizenshipLevel = level;
        User user = mock(User.class);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getUserStats()).thenReturn(stats);
        return user;
    }

    private static TestConfig enabledConfig() {
        return new TestConfig().with("earnings.enabled", "1");
    }

    private static class TestConfig implements ConfigSource {
        private final Map<String, String> values = new HashMap<>();

        TestConfig with(String key, String value) {
            this.values.put(key, value);
            return this;
        }

        @Override
        public boolean getBoolean(String key, boolean defaultValue) {
            return this.values.getOrDefault(key, defaultValue ? "1" : "0").equals("1");
        }

        @Override
        public int getInt(String key, int defaultValue) {
            return Integer.parseInt(this.values.getOrDefault(key, String.valueOf(defaultValue)));
        }

        @Override
        public String getValue(String key, String defaultValue) {
            return this.values.getOrDefault(key, defaultValue);
        }
    }

    private static class TestClaims implements ClaimRepository {
        private final Set<String> claims = new HashSet<>();

        @Override
        public boolean hasClaim(int userId, String category, String periodKey) {
            return this.claims.contains(key(userId, category, periodKey));
        }

        @Override
        public boolean recordClaim(int userId, String category, String periodKey, int claimedAt) {
            return this.claims.add(key(userId, category, periodKey));
        }

        private String key(int userId, String category, String periodKey) {
            return userId + ":" + category + ":" + periodKey;
        }
    }

    private static class TestRewards implements RewardApplier {
        private final List<EarningsReward> granted = new ArrayList<>();

        @Override
        public void grant(polaris.hotel.users.User user, List<EarningsReward> rewards) {
            this.granted.addAll(rewards);
        }
    }

    private static class TestNativeIntegration implements EarningsCenterManager.NativeIntegration {
        private final EarningsCategory category;
        private final List<EarningsReward> rewards = new ArrayList<>();
        private int claims = 0;

        private TestNativeIntegration(EarningsCategory category) {
            this.category = category;
        }

        private TestNativeIntegration withReward(EarningsReward reward) {
            this.rewards.add(reward);
            return this;
        }

        @Override
        public boolean handles(EarningsCategory category) {
            return this.category == category;
        }

        @Override
        public boolean hasClaim(polaris.hotel.users.User user, EarningsCategory category) {
            return handles(category) && !this.rewards.isEmpty();
        }

        @Override
        public List<EarningsReward> rewards(polaris.hotel.users.User user, EarningsCategory category) {
            return handles(category) ? List.copyOf(this.rewards) : List.of();
        }

        @Override
        public boolean claim(polaris.hotel.users.User user, EarningsCategory category) {
            if (!hasClaim(user, category)) {
                return false;
            }

            this.claims++;
            this.rewards.clear();
            return true;
        }
    }
}
