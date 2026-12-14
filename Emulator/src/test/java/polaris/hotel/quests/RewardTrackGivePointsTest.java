package polaris.hotel.quests;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** The RCON / CMS points grant: a held state takes the points, an absent one is raised in the database only. */
class RewardTrackGivePointsTest {

    private static class Fixture extends RewardTrackManager {
        final List<String> stored = new ArrayList<>();
        final AtomicInteger loads = new AtomicInteger();
        int startingPoints = 100;
        boolean failSaves;
        boolean failStores;

        Fixture() {
            super(false);
            this.register(new RewardTrack("season_1", "blue", 1, 0, 0, false, 1.0, 0, 0, 0));
        }

        RewardTrack track() {
            return this.getTrack("season_1");
        }

        @Override
        protected UserRewardTrackState load(int userId, String trackId) {
            this.loads.incrementAndGet();
            return new UserRewardTrackState(trackId, this.startingPoints, false);
        }

        @Override
        protected boolean saveTrackNow(int userId, UserRewardTrackState state) {
            return !this.failSaves;
        }

        @Override
        protected boolean addStoredPoints(int userId, String trackId, int amount) {
            this.stored.add(userId + ":" + trackId + ":" + amount);
            return !this.failStores;
        }
    }

    @Test
    void aUserWhoseTrackIsNotHeldIsRaisedInTheDatabaseWithoutLoadingIt() {
        Fixture manager = new Fixture();

        assertTrue(manager.givePoints(7, manager.track(), 250));

        assertEquals(List.of("7:season_1:250"), manager.stored);
        assertEquals(0, manager.loads.get(), "an offline grant keeps nothing in memory");
        manager.stateFor(7, manager.track());
        assertEquals(1, manager.loads.get(), "the next visit reads the row again");
    }

    @Test
    void aHeldStateTakesThePointsAndIsSaved() {
        Fixture manager = new Fixture();
        UserRewardTrackState state = manager.stateFor(7, manager.track());

        assertTrue(manager.givePoints(7, manager.track(), 250));

        assertEquals(350, state.getPoints());
        assertTrue(manager.stored.isEmpty(), "the held state is the one saved, not a separate row update");
    }

    @Test
    void theTotalStopsAtTheLargestInt() {
        Fixture manager = new Fixture();
        manager.startingPoints = Integer.MAX_VALUE - 10;
        UserRewardTrackState state = manager.stateFor(7, manager.track());

        assertTrue(manager.givePoints(7, manager.track(), 250));

        assertEquals(Integer.MAX_VALUE, state.getPoints());
    }

    @Test
    void aFailedSaveGivesNothing() {
        Fixture manager = new Fixture();
        UserRewardTrackState state = manager.stateFor(7, manager.track());
        manager.failSaves = true;

        assertFalse(manager.givePoints(7, manager.track(), 250));
        assertEquals(100, state.getPoints());

        Fixture offline = new Fixture();
        offline.failStores = true;
        assertFalse(offline.givePoints(7, offline.track(), 250));
    }

    @Test
    void nothingIsGivenForABadRequest() {
        Fixture manager = new Fixture();

        assertFalse(manager.givePoints(0, manager.track(), 250));
        assertFalse(manager.givePoints(7, null, 250));
        assertFalse(manager.givePoints(7, manager.track(), 0));
        assertTrue(manager.stored.isEmpty());
    }
}
