package polaris.hotel.livecam;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * One-time livecam tickets. The CMS asks for one per signed-in user (through the CMS API) and hands it to the
 * viewer page, which sends it as its login ticket. Only a SHA-256 hash is kept, a ticket works once and only
 * until it expires, and the number waiting is capped per user and in total so nobody can fill the memory.
 */
public final class LivecamTickets {

    /** What a livecam ticket starts with; a normal login ticket never does. */
    public static final String PREFIX = "livecam.";

    static final int MAX_PENDING = 2000;
    static final int MAX_PENDING_PER_USER = 5;

    private record Pending(int userId, long expiresAtMillis) {}

    private final SecureRandom random = new SecureRandom();
    private final Map<String, Pending> pending = new LinkedHashMap<>();

    /** Whether {@code ticket} is meant for the livecam (it may still be wrong or used). */
    public static boolean isLivecamTicket(String ticket) {
        return ticket != null && ticket.startsWith(PREFIX);
    }

    /** A new ticket for the CMS user {@code userId}, or null when that user or the hotel has too many waiting. */
    public synchronized String issue(int userId, long nowMillis, int ttlSeconds) {
        if (userId <= 0) {
            return null;
        }
        this.prune(nowMillis);
        if (this.pending.size() >= MAX_PENDING) {
            return null;
        }
        long forUser = this.pending.values().stream()
                .filter(entry -> entry.userId() == userId)
                .count();
        if (forUser >= MAX_PENDING_PER_USER) {
            return null;
        }
        byte[] bytes = new byte[32];
        this.random.nextBytes(bytes);
        String ticket = PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        this.pending.put(hash(ticket), new Pending(userId, nowMillis + ttlSeconds * 1000L));
        return ticket;
    }

    /** The CMS user a ticket was issued for, using it up; 0 when it is unknown, used or expired. */
    public synchronized int consume(String ticket, long nowMillis) {
        if (!isLivecamTicket(ticket) || ticket.length() > 128) {
            return 0;
        }
        Pending entry = this.pending.remove(hash(ticket));
        if (entry == null || nowMillis >= entry.expiresAtMillis()) {
            return 0;
        }
        return entry.userId();
    }

    synchronized int pendingCount() {
        return this.pending.size();
    }

    private void prune(long nowMillis) {
        Iterator<Pending> entries = this.pending.values().iterator();
        while (entries.hasNext()) {
            if (nowMillis >= entries.next().expiresAtMillis()) {
                entries.remove();
            }
        }
    }

    private static String hash(String ticket) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(ticket.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
