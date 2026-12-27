package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import polaris.database.SqlQueries;
import polaris.hotel.economy.EconomyLedger;
import polaris.hotel.economy.EconomyOperation;
import polaris.hotel.gameclients.GameClient;
import polaris.hotel.users.User;
import polaris.hotel.users.UserInfo;
import polaris.hotel.users.UserStats;
import polaris.messages.outgoing.MessageComposer;
import polaris.messages.outgoing.quests.RewardTrackPremiumPurchaseResultComposer;
import polaris.messages.outgoing.quests.RewardTracksComposer;

/** Reward track payment, claim and load failures must never pay twice, take money for nothing or wipe progress. */
class RewardTrackSafetyTest {

    private static User user(int userId) {
        User user = mock(User.class);
        UserInfo info = mock(UserInfo.class);
        when(info.getId()).thenReturn(userId);
        when(info.getCredits()).thenReturn(1000);
        when(info.getCurrencyAmount(anyInt())).thenReturn(1000);
        when(user.getUserInfo()).thenReturn(info);
        when(user.getUserStats()).thenReturn(mock(UserStats.class));
        when(user.getClient()).thenReturn(mock(GameClient.class));
        return user;
    }

    private static RewardTrack track() {
        RewardTrack track = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        track.addPrize(new RewardTrack.Prize("p1", 0, 0, "credits", "", 5, false, 1));
        return track;
    }

    /** A manager without a database whose storage hooks the tests can steer. */
    private static class Fixture extends RewardTrackManager {
        final List<List<EconomyOperation>> payments = new ArrayList<>();
        final List<String> events = new ArrayList<>();
        Exception paymentFailure;
        Boolean claimInserted = true;
        boolean failLoads;
        final AtomicInteger loads = new AtomicInteger();

        Fixture() {
            super(false);
            this.register(track());
        }

        @Override
        protected UserRewardTrackState load(int userId, String trackId) {
            this.loads.incrementAndGet();
            return this.failLoads ? null : new UserRewardTrackState(trackId, 100, false);
        }

        @Override
        protected void applyPayment(User user, List<EconomyOperation> operations) throws SQLException {
            if (this.paymentFailure instanceof SQLException sql) throw sql;
            if (this.paymentFailure instanceof RuntimeException runtime) throw runtime;
            this.payments.add(operations);
            this.events.add("paid");
        }

        @Override
        protected boolean saveTrackNow(int userId, UserRewardTrackState state) {
            this.events.add("saved premium=" + state.isPremium());
            return true;
        }

        @Override
        protected boolean recordClaim(int userId, String trackId, String prizeId) {
            if (this.claimInserted == null) {
                throw new SqlQueries.DataAccessException("down", new SQLException("down"));
            }
            return this.claimInserted;
        }
    }

    @Test
    void premiumIsNotSoldForASeasonThatIsNotRunning() {
        Fixture manager = new Fixture();
        RewardTrack ended = new RewardTrack("season_0", "blue", 1, 1, 2, true, 1.5, 50, 25, 10);
        manager.register(ended);
        User user = user(7);

        assertEquals(RewardTrackManager.PREMIUM_TRACK_NOT_FOUND, manager.purchasePremium(user, "season_0"));
        assertTrue(manager.payments.isEmpty(), "nothing is paid for a season that has ended");
    }

    @Test
    void premiumIsNotSoldToASafetyLockedAccount() {
        Fixture manager = new Fixture();
        User user = user(7);
        when(user.refusesPurchaseWhileSafetyLocked()).thenReturn(true);

        assertEquals(RewardTrackManager.PREMIUM_FAILED, manager.purchasePremium(user, "season_1"));
        assertTrue(manager.payments.isEmpty());

        when(user.refusesPurchaseWhileSafetyLocked()).thenReturn(false);
        assertEquals(RewardTrackManager.RESULT_OK, manager.purchasePremium(user, "season_1"));
    }

    @Test
    void prizesAreNotClaimedOnASeasonThatIsNotRunning() {
        Fixture manager = new Fixture();
        RewardTrack ended = new RewardTrack("season_0", "blue", 1, 1, 2, true, 1.5, 50, 25, 10);
        ended.addPrize(new RewardTrack.Prize("p1", 10, 0, "credits", "", 5, false, 1));
        manager.register(ended);
        RewardTrack later = new RewardTrack("season_9", "blue", 1, Integer.MAX_VALUE - 1, 0, false, 1, 0, 0, 0);
        later.addPrize(new RewardTrack.Prize("p1", 10, 0, "credits", "", 5, false, 1));
        manager.register(later);
        User user = user(7);

        assertEquals(RewardTrackManager.CLAIM_TRACK_NOT_FOUND, manager.claim(user, "season_0", "p1"));
        assertEquals(RewardTrackManager.CLAIM_TRACK_NOT_FOUND, manager.claim(user, "season_9", "p1"));
        assertFalse(manager.stateFor(user, ended).isClaimed("p1"), "nothing is stored for a season that has ended");
        assertFalse(manager.stateFor(user, later).isClaimed("p1"), "nor for one that has not started");
        assertEquals(
                RewardTrackManager.RESULT_OK, manager.claim(user, "season_1", "p1"), "the running season still pays");
    }

    @Test
    void anEndedSeasonPaysItsEarnedPrizesDuringTheClaimGraceOnly() {
        int now = 1_000_000;
        int day = 86_400;
        Fixture manager = new Fixture() {
            @Override
            protected int now() {
                return now;
            }
        };
        RewardTrack ended = new RewardTrack("season_0", "blue", 0, now - 30 * day, now - day, true, 1.5, 50, 25, 10);
        RewardTrack.Task task = new RewardTrack.Task("talk", "chat_with_someone", "", false, 1);
        task.addLevel(new RewardTrack.Level(2, 10, false));
        ended.addTask(task);
        ended.addPrize(new RewardTrack.Prize("p1", 10, 0, "credits", "", 5, false, 1));
        manager.register(ended);
        RewardTrack longAgo = new RewardTrack("season_x", "blue", 0, 1, now - 8 * day, false, 1, 0, 0, 0);
        longAgo.addPrize(new RewardTrack.Prize("p1", 10, 0, "credits", "", 5, false, 1));
        manager.register(longAgo);
        RewardTrack nothingLeft = new RewardTrack("season_y", "blue", 0, 1, now - day, false, 1, 0, 0, 0);
        nothingLeft.addPrize(new RewardTrack.Prize("big", 5000, 0, "credits", "", 5, false, 1));
        manager.register(nothingLeft);
        User user = user(7);

        RewardTracksComposer list = manager.rewardTracks(user, false);
        assertEquals(
                List.of("season_0", "season_1"),
                list.getTracks().stream().map(RewardTracksComposer.Track::id).toList(),
                "an ended season is listed only to a player with something to collect, and only in its grace");
        assertEquals(Map.of("season_0", now - day + 7 * day), list.getClaimOnlyUntil());

        // The season is over for everything but claiming.
        manager.progress(user, QuestGoalType.TALK_IN_ROOM, 5);
        assertEquals(0, manager.stateFor(user, ended).progressOf("talk"));
        assertEquals(RewardTrackManager.PREMIUM_TRACK_NOT_FOUND, manager.purchasePremium(user, "season_0"));

        assertEquals(RewardTrackManager.RESULT_OK, manager.claim(user, "season_0", "p1"));
        assertEquals(RewardTrackManager.CLAIM_TRACK_NOT_FOUND, manager.claim(user, "season_x", "p1"), "grace over");
        assertEquals(
                List.of("season_1"),
                manager.rewardTracks(user, false).getTracks().stream()
                        .map(RewardTracksComposer.Track::id)
                        .toList(),
                "collected: the ended season leaves the list");
    }

    @Test
    void aDucketPrizePaysWhatItShowsToHabboClubMembersToo() {
        Fixture manager = new Fixture();
        manager.getTrack("season_1").addPrize(new RewardTrack.Prize("ducks", 10, 0, "duckets", "", 50, false, 2));
        User member = user(7);
        when(member.getUserStats().hasActiveClub()).thenReturn(true);

        assertEquals(RewardTrackManager.RESULT_OK, manager.claim(member, "season_1", "ducks"));
        verify(member).givePoints(eq(Quest.REWARD_DUCKETS), eq(50), anyString(), anyString(), eq(7));

        // The quests keep the official rule: HC members earn double duckets there.
        User questMember = user(8);
        when(questMember.getUserStats().hasActiveClub()).thenReturn(true);
        QuestRewards.grantActivityPoints(questMember, Quest.REWARD_DUCKETS, 50, "quest:8");
        verify(questMember).givePoints(eq(Quest.REWARD_DUCKETS), eq(100), anyString(), eq("quest:8"), eq(8));
    }

    @Test
    void premiumIsNotGrantedWhenTheLedgerRefusesThePayment() {
        Fixture manager = new Fixture();
        User user = user(7);
        manager.paymentFailure = new SQLException("ledger down");

        assertEquals(RewardTrackManager.PREMIUM_FAILED, manager.purchasePremium(user, "season_1"));
        UserRewardTrackState state = manager.stateFor(user, manager.getTrack("season_1"));
        assertFalse(state.isPremium());
        assertEquals(100, state.getPoints(), "no instant points without payment");

        manager.paymentFailure = new IllegalArgumentException("balance");
        assertEquals(RewardTrackManager.PREMIUM_FAILED, manager.purchasePremium(user, "season_1"));
        assertFalse(state.isPremium());
        assertTrue(manager.events.isEmpty(), "nothing is saved for a failed payment");
    }

    @Test
    void premiumIsPaidInOneBatchWithFixedIdsAndSavedBeforeTheReply() {
        Fixture manager = new Fixture();
        User user = user(7);
        GameClient client = user.getClient();
        doAnswer(invocation -> {
                    MessageComposer composer = invocation.getArgument(0);
                    if (composer instanceof RewardTrackPremiumPurchaseResultComposer) manager.events.add("reply");
                    return null;
                })
                .when(client)
                .sendResponse(any(MessageComposer.class));

        assertEquals(RewardTrackManager.RESULT_OK, manager.purchasePremium(user, "season_1"));

        assertEquals(1, manager.payments.size(), "credits and diamonds are one ledger transaction");
        List<EconomyOperation> batch = manager.payments.getFirst();
        assertEquals(2, batch.size());
        assertEquals("reward_track_premium:7:season_1:credits", batch.getFirst().operationId());
        assertEquals(EconomyLedger.CREDITS, batch.getFirst().currencyType());
        assertEquals(-10, batch.getFirst().delta());
        assertEquals("reward_track_premium:7:season_1:diamonds", batch.get(1).operationId());
        assertEquals(QuestRewards.DIAMONDS_POINT_TYPE, batch.get(1).currencyType());
        assertEquals(-25, batch.get(1).delta());
        assertEquals(List.of("paid", "saved premium=true", "reply"), manager.events);
        assertEquals(150, manager.stateFor(user, manager.getTrack("season_1")).getPoints());
    }

    @Test
    void premiumPaysThePremiumLevelsAlreadyReachedOnce() {
        Fixture manager = new Fixture();
        User user = user(7);
        RewardTrack track = manager.getTrack("season_1");
        RewardTrack.Task task = new RewardTrack.Task("talk", "chat_with_someone", "", false, 1);
        task.addLevel(new RewardTrack.Level(2, 10, false));
        task.addLevel(new RewardTrack.Level(4, 20, true));
        task.addLevel(new RewardTrack.Level(8, 40, true));
        track.addTask(task);
        UserRewardTrackState state = manager.stateFor(user, track);

        manager.setTaskProgress(user, track, task, 5);
        assertEquals(110, state.getPoints(), "without the pass only the free level pays");

        // Lowered after reaching 5: the level reached at the peak still counts.
        manager.setTaskProgress(user, track, task, 1);
        assertEquals(RewardTrackManager.RESULT_OK, manager.purchasePremium(user, "season_1"));
        assertEquals(190, state.getPoints(), "50 instant points and the 20-point premium level at 1.5x");

        assertEquals(RewardTrackManager.PREMIUM_ALREADY_OWNED, manager.purchasePremium(user, "season_1"));
        manager.setTaskProgress(user, track, task, 5);
        assertEquals(190, state.getPoints(), "the back-paid level is not paid again");
        manager.setTaskProgress(user, track, task, 8);
        assertEquals(250, state.getPoints(), "the next premium level pays as before");
    }

    @Test
    void aFreePassTakesNoPayment() {
        RewardTrack free = new RewardTrack("free", "blue", 1, 0, 0, true, 1, 0, 0, 0);
        assertTrue(RewardTrackManager.premiumOperations(7, free).isEmpty());
    }

    @Test
    void aClaimRowThatAlreadyExistsGrantsNothing() {
        Fixture manager = new Fixture();
        User user = user(7);
        manager.claimInserted = false;

        assertEquals(RewardTrackManager.CLAIM_ALREADY_CLAIMED, manager.claim(user, "season_1", "p1"));
        verify(user, never()).giveCredits(anyInt(), anyString(), anyString(), any());
        verify(user, never()).giveCredits(anyInt(), anyString());
        assertTrue(manager.stateFor(user, manager.getTrack("season_1")).isClaimed("p1"));
    }

    @Test
    void aFailedClaimWriteGrantsNothingAndCanBeRetried() {
        Fixture manager = new Fixture();
        User user = user(7);
        manager.claimInserted = null;

        assertEquals(RewardTrackManager.CLAIM_FAILED, manager.claim(user, "season_1", "p1"));
        verify(user, never()).giveCredits(anyInt(), anyString(), anyString(), any());
        assertFalse(manager.stateFor(user, manager.getTrack("season_1")).isClaimed("p1"));

        manager.claimInserted = true;
        assertEquals(RewardTrackManager.RESULT_OK, manager.claim(user, "season_1", "p1"));
        // The grant's ledger id carries the claim's second, so a re-created prize is not skipped as a replay.
        verify(user).giveCredits(eq(5), eq("quests.reward"), startsWith("reward_track:7:season_1:p1@"), eq(7));
        assertEquals(RewardTrackManager.CLAIM_ALREADY_CLAIMED, manager.claim(user, "season_1", "p1"));
    }

    @Test
    void aPrizeThatCannotBeDeliveredIsNotMarkedClaimed() {
        Fixture manager = new Fixture();
        User user = user(7);
        manager.getTrack("season_1").addPrize(new RewardTrack.Prize("bot", 0, 0, "bot", "no figure here", 1, false, 2));

        assertEquals(RewardTrackManager.CLAIM_FAILED, manager.claim(user, "season_1", "bot"));
        assertFalse(manager.stateFor(user, manager.getTrack("season_1")).isClaimed("bot"));
    }

    @Test
    void wiredAddsOnTopOfTheCountReadUnderTheLock() {
        Fixture manager = new Fixture();
        User user = user(7);
        RewardTrack track = manager.getTrack("season_1");
        RewardTrack.Task task = new RewardTrack.Task("talk", "chat_with_someone", "", false, 1);
        task.addLevel(new RewardTrack.Level(100, 10, false));
        track.addTask(task);

        manager.setTaskProgress(user, track, task, 5);
        assertEquals(6, manager.addTaskProgress(user, track, task, 1));
        assertEquals(7, manager.addTaskProgress(user, track, task, 1));
        assertEquals(7, manager.stateFor(user, track).progressOf("talk"));
    }

    @Test
    void aFailedLoadIsNotCachedAndFailsTheAction() {
        Fixture manager = new Fixture();
        User user = user(7);
        RewardTrack track = manager.getTrack("season_1");
        manager.failLoads = true;

        assertNull(manager.stateFor(user, track));
        assertEquals(RewardTrackManager.CLAIM_FAILED, manager.claim(user, "season_1", "p1"));
        assertEquals(RewardTrackManager.PREMIUM_FAILED, manager.purchasePremium(user, "season_1"));
        manager.progress(user, QuestGoalType.TALK_IN_ROOM, 1);
        assertNotNull(manager.rewardTracks(user, false));
        assertTrue(manager.payments.isEmpty());
        assertTrue(manager.events.isEmpty(), "an unloaded state is never saved");

        manager.failLoads = false;
        UserRewardTrackState state = manager.stateFor(user, track);
        assertNotNull(state, "the next access loads again");
        assertEquals(100, state.getPoints());
        int loads = manager.loads.get();
        manager.stateFor(user, track);
        assertEquals(loads, manager.loads.get(), "a successful load is cached");
    }

    @Test
    void operationIdsAreDeterministicAndFitTheLedgerColumn() {
        String longId = "x".repeat(64);
        String prize = RewardTrackManager.prizeOperationId(2_000_000_000, longId, longId);
        String premium = RewardTrackManager.premiumOperationId(2_000_000_000, longId, "diamonds");

        assertTrue(prize.length() <= 96, prize);
        assertTrue(premium.length() <= 96, premium);
        assertEquals(prize, RewardTrackManager.prizeOperationId(2_000_000_000, longId, longId));
        assertNotEquals(prize, RewardTrackManager.prizeOperationId(2_000_000_000, longId, longId + "y"));
        assertTrue(premium.startsWith("reward_track_premium:2000000000:") && premium.endsWith(":diamonds"));
        assertNotEquals(premium, RewardTrackManager.premiumOperationId(2_000_000_000, longId, "credits"));
        assertEquals("reward_track:3:s:p", RewardTrackManager.prizeOperationId(3, "s", "p"));
        assertEquals("reward_track:3:s:p@1800000000", RewardTrackManager.prizeOperationId(3, "s", "p", 1_800_000_000L));
        assertTrue(RewardTrackManager.prizeOperationId(3, longId, longId, 1_800_000_000L)
                        .length()
                <= 96);
    }

    @Test
    void aTrackRecreatedForAnotherSeasonIsANewPremiumPurchase() {
        RewardTrack open = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        RewardTrack winter =
                new RewardTrack("season_1", "blue", 1, 1_800_000_000, 1_802_000_000, true, 1.5, 50, 25, 10);
        RewardTrack spring =
                new RewardTrack("season_1", "blue", 1, 1_810_000_000, 1_812_000_000, true, 1.5, 50, 25, 10);

        assertEquals("season_1", RewardTrackManager.premiumTrackKey(open));
        assertNotEquals(RewardTrackManager.premiumTrackKey(winter), RewardTrackManager.premiumTrackKey(spring));
        assertNotEquals(
                RewardTrackManager.premiumOperations(7, winter).get(0).operationId(),
                RewardTrackManager.premiumOperations(7, spring).get(0).operationId());
    }

    @Test
    void aTrackRecreatedWithTheSameIdAndNoWindowIsANewPremiumPurchase() {
        RewardTrack legacy = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        RewardTrack first = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        first.setCreatedMs(1_790_000_000_000L);
        RewardTrack again = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        again.setCreatedMs(1_790_000_600_000L);

        // Rows from before created_ms keep the key old purchases were booked under.
        assertEquals("season_1", RewardTrackManager.premiumTrackKey(legacy));
        assertEquals("season_1#1790000000000", RewardTrackManager.premiumTrackKey(first));
        assertNotEquals(
                RewardTrackManager.premiumOperations(7, first).get(0).operationId(),
                RewardTrackManager.premiumOperations(7, again).get(0).operationId());
        assertNotEquals(
                RewardTrackManager.premiumOperations(7, legacy).get(1).operationId(),
                RewardTrackManager.premiumOperations(7, again).get(1).operationId());
    }

    @Test
    void anEditedTrackKeepsItsPremiumKey() {
        RewardTrack track = new RewardTrack("season_1", "blue", 1, 0, 0, true, 1.5, 50, 25, 10);
        track.setCreatedMs(1_790_000_000_000L);
        RewardTrack edited = new RewardTrack("season_1", "red", 4, 0, 0, true, 2.0, 80, 25, 10);
        edited.setCreatedMs(1_790_000_000_000L);

        assertEquals(RewardTrackManager.premiumTrackKey(track), RewardTrackManager.premiumTrackKey(edited));
    }
}
