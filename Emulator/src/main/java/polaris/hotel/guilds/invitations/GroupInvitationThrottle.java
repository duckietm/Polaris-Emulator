package polaris.hotel.guilds.invitations;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.LongSupplier;

/**
 * How often invitations may be made (AIR result 14): an invitee gets at most {@link #PER_TARGET} invitations per
 * {@link #TARGET_WINDOW_NS} and the same group at most once in that time; an inviter sends at most {@link
 * #PER_INVITER} per {@link #INVITER_WINDOW_NS}. In memory only: a restart forgets it.
 */
final class GroupInvitationThrottle {
    static final int PER_TARGET = 5;
    static final long TARGET_WINDOW_NS = 30_000_000_000L;
    static final int PER_INVITER = 20;
    static final long INVITER_WINDOW_NS = 60_000_000_000L;
    private static final int MAX_TRACKED = 10_000;

    private final LongSupplier nanos;
    private final Map<Integer, Deque<Long>> byTarget = new ConcurrentHashMap<>();
    private final Map<Long, Long> byTargetGroup = new ConcurrentHashMap<>();
    private final Map<Integer, Deque<Long>> byInviter = new ConcurrentHashMap<>();

    GroupInvitationThrottle(LongSupplier nanos) {
        this.nanos = nanos;
    }

    /** Whether one more invitation of the target to the group, by the inviter (0 = WIRED, not counted), may go. */
    synchronized boolean allows(int inviterId, int targetId, int guildId) {
        long now = this.nanos.getAsLong();
        Long last = this.byTargetGroup.get(key(targetId, guildId));
        if (last != null && now - last < TARGET_WINDOW_NS) return false;
        if (recent(this.byTarget.get(targetId), now, TARGET_WINDOW_NS) >= PER_TARGET) return false;
        return inviterId <= 0 || recent(this.byInviter.get(inviterId), now, INVITER_WINDOW_NS) < PER_INVITER;
    }

    /** Counts an invitation that was made. */
    synchronized void record(int inviterId, int targetId, int guildId) {
        long now = this.nanos.getAsLong();
        if (this.byTargetGroup.size() > MAX_TRACKED) this.forgetOld(now);
        this.byTargetGroup.put(key(targetId, guildId), now);
        this.byTarget.computeIfAbsent(targetId, _ -> new ArrayDeque<>()).addLast(now);
        if (inviterId > 0)
            this.byInviter.computeIfAbsent(inviterId, _ -> new ArrayDeque<>()).addLast(now);
    }

    private void forgetOld(long now) {
        this.byTargetGroup.values().removeIf(at -> now - at >= TARGET_WINDOW_NS);
        this.byTarget.values().removeIf(times -> recent(times, now, TARGET_WINDOW_NS) == 0);
        this.byInviter.values().removeIf(times -> recent(times, now, INVITER_WINDOW_NS) == 0);
    }

    private static int recent(Deque<Long> times, long now, long window) {
        if (times == null) return 0;
        while (!times.isEmpty() && now - times.peekFirst() >= window) times.removeFirst();
        return times.size();
    }

    private static long key(int targetId, int guildId) {
        return ((long) targetId << 32) | (guildId & 0xffffffffL);
    }
}
