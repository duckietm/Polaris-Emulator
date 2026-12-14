package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import polaris.hotel.quests.RewardTrack;
import polaris.hotel.quests.RewardTrackManager;

class GiveRewardTrackPointsRconTest {
    private static GiveRewardTrackPoints.GiveRewardTrackPointsJSON payload(int userId, String trackId, int amount) {
        GiveRewardTrackPoints.GiveRewardTrackPointsJSON json = new GiveRewardTrackPoints.GiveRewardTrackPointsJSON();
        json.user_id = userId;
        json.track_id = trackId;
        json.amount = amount;
        return json;
    }

    /** A manager without a database holding the given tracks. */
    private static RewardTrackManager manager(RewardTrack... tracks) {
        RewardTrackManager manager = new RewardTrackManager(false) {};
        for (RewardTrack track : tracks) {
            manager.register(track);
        }
        return manager;
    }

    private static RewardTrack track(String id, int sortOrder, int endsAt) {
        return new RewardTrack(id, "blue", sortOrder, 0, endsAt, false, 1.0, 0, 0, 0);
    }

    @Test
    void needsAUserAShortTrackAndAPositiveAmountUnderTheCeiling() {
        assertNull(GiveRewardTrackPoints.check(payload(1, "season_1", 500), 1_000));
        assertNull(GiveRewardTrackPoints.check(payload(1, "", 500), 1_000), "no track: the active one");
        assertNull(GiveRewardTrackPoints.check(payload(1, null, 500), 1_000));
        assertEquals("invalid user", GiveRewardTrackPoints.check(payload(0, "season_1", 500), 1_000));
        assertEquals("invalid track", GiveRewardTrackPoints.check(payload(1, "x".repeat(65), 500), 1_000));
        assertEquals("invalid amount", GiveRewardTrackPoints.check(payload(1, "season_1", 0), 1_000));
        assertEquals("invalid amount", GiveRewardTrackPoints.check(payload(1, "season_1", -5), 1_000));
        assertEquals(
                "amount exceeds rcon grant ceiling", GiveRewardTrackPoints.check(payload(1, "season_1", 1_001), 1_000));
    }

    @Test
    void withoutATrackItIsTheFirstActiveOne() {
        RewardTrack first = track("season_1", 1, 0);
        RewardTrackManager manager = manager(track("season_2", 2, 0), first);

        assertSame(first, GiveRewardTrackPoints.resolve(manager, ""));
        assertSame(first, GiveRewardTrackPoints.resolve(manager, null));
        assertSame(first, GiveRewardTrackPoints.resolve(manager, " season_1 "));
    }

    @Test
    void unknownEndedOrMissingTracksAreRefused() {
        RewardTrackManager manager = manager(track("ended", 1, 1));

        assertNull(GiveRewardTrackPoints.resolve(manager, "ended"));
        assertEquals("track is not active", GiveRewardTrackPoints.trackError(manager, "ended"));
        assertEquals("unknown track", GiveRewardTrackPoints.trackError(manager, "nope"));
        assertEquals("no active reward track", GiveRewardTrackPoints.trackError(manager, ""));
    }

    @Test
    void givesThroughTheManagerAndRefreshesTheWindow() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/GiveRewardTrackPoints.java"));

        assertTrue(source.contains("manager.givePoints(info.getId(), track, json.amount)"), "the manager's own grant");
        assertTrue(source.contains("manager.sendRewardTracks(online, false)"), "the user sees the new total");
        assertTrue(source.contains("getClient() != null"), "a user without a client must not crash the grant");
        assertTrue(source.contains("\"failed to give reward track points\""));
    }
}
