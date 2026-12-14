package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.function.IntPredicate;
import org.junit.jupiter.api.Test;
import polaris.hotel.permissions.TemporaryRanks;

class GiveTemporaryRankRconTest {
    private static final IntPredicate RANKS_1_TO_7 = id -> id >= 1 && id <= 7;

    private static GiveTemporaryRank.GiveTemporaryRankJSON payload() {
        GiveTemporaryRank.GiveTemporaryRankJSON json = new GiveTemporaryRank.GiveTemporaryRankJSON();
        json.user_id = 1;
        json.rank = 2;
        json.duration = 3600;
        return json;
    }

    @Test
    void needsAUserAnExistingRankUnderTheCeilingAndADuration() {
        assertNull(GiveTemporaryRank.check(payload(), 2, RANKS_1_TO_7));

        GiveTemporaryRank.GiveTemporaryRankJSON json = payload();
        json.user_id = 0;
        assertEquals("invalid user", GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));

        json = payload();
        json.rank = 0;
        assertEquals("invalid rank", GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));
        json.rank = 4;
        assertEquals("rank exceeds rcon ceiling", GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));
        json.rank = 9;
        assertEquals("invalid rank", GiveTemporaryRank.check(json, 12, RANKS_1_TO_7));

        json = payload();
        json.duration = 0;
        assertEquals("invalid duration", GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));
        json.duration = GiveTemporaryRank.MAX_DURATION_SECONDS + 1;
        assertEquals("duration exceeds rcon grant ceiling", GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));
        json.duration = GiveTemporaryRank.MAX_DURATION_SECONDS;
        assertNull(GiveTemporaryRank.check(json, 2, RANKS_1_TO_7));
    }

    @Test
    void theDefaultCeilingIsNoStaffRank() {
        assertEquals(2, GiveTemporaryRank.DEFAULT_MAX_RANK);
        assertEquals(2, GiveTemporaryRank.parseMaxRank(null));
        assertEquals(2, GiveTemporaryRank.parseMaxRank("abc"));
        assertEquals(2, GiveTemporaryRank.parseMaxRank("0"));
        assertEquals(3, GiveTemporaryRank.parseMaxRank(" 3 "));
    }

    @Test
    void neverTouchesStaffNorDemotes() {
        assertNull(GiveTemporaryRank.checkTarget(1, 1, 2, 2), "a member may become VIP");
        assertNull(GiveTemporaryRank.checkTarget(1, 2, 2, 2), "a running VIP may be extended");

        assertEquals("user rank exceeds rcon ceiling", GiveTemporaryRank.checkTarget(5, 5, 2, 2));
        assertEquals(
                "user rank exceeds rcon ceiling",
                GiveTemporaryRank.checkTarget(1, 5, 2, 2),
                "a temporary staff rank is left alone");
        assertEquals(
                "user rank exceeds rcon ceiling",
                GiveTemporaryRank.checkTarget(5, 1, 2, 2),
                "a staff member on a temporary lower rank is left alone");

        assertEquals("user already has this rank", GiveTemporaryRank.checkTarget(2, 2, 2, 3));
        assertEquals("user already has this rank", GiveTemporaryRank.checkTarget(1, 3, 2, 3));
    }

    @Test
    void theSameRunningRankGetsTheTimeAdded() {
        int now = 1_000_000;
        assertEquals(now + 60, GiveTemporaryRank.expiresAt(null, 2, 60, now));

        TemporaryRanks.Row vip = new TemporaryRanks.Row(1, 2, 1, now + 100, "rcon", "rcon");
        assertEquals(now + 160, GiveTemporaryRank.expiresAt(vip, 2, 60, now));
        assertEquals(now + 60, GiveTemporaryRank.expiresAt(vip, 3, 60, now), "another rank starts afresh");

        TemporaryRanks.Row overdue = new TemporaryRanks.Row(1, 2, 1, now - 100, "rcon", "rcon");
        assertEquals(now + 60, GiveTemporaryRank.expiresAt(overdue, 2, 60, now));

        TemporaryRanks.Row longRun =
                new TemporaryRanks.Row(1, 2, 1, now + GiveTemporaryRank.MAX_DURATION_SECONDS - 10, "rcon", "rcon");
        assertEquals(
                now + GiveTemporaryRank.MAX_DURATION_SECONDS,
                GiveTemporaryRank.expiresAt(longRun, 2, GiveTemporaryRank.MAX_DURATION_SECONDS, now));
    }

    @Test
    void keepsTheTimerThroughTheRankChange() {
        assertTrue(TemporaryRanks.keepsTimer(GiveTemporaryRank.VIA));
    }
}
