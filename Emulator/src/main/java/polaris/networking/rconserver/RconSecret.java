package polaris.networking.rconserver;

import com.google.gson.JsonElement;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * The optional shared secret of the RCON listener ({@code rcon.secret}, environment {@code RCON_SECRET}).
 *
 * <p>Without it the listener trusts every program that can reach the port from an address in {@code rcon.allowed}.
 * With it every request must also carry {@code "secret"} with the same value, so a different program on an allowed
 * machine (another site on the same server, a request forged through the website) cannot run commands.
 */
final class RconSecret {

    /** Below this length a secret is easy to guess; the listener warns at startup. */
    static final int RECOMMENDED_MIN_LENGTH = 24;

    private RconSecret() {}

    /** Whether a secret is configured at all. */
    static boolean isConfigured(String configured) {
        return configured != null && !configured.isBlank();
    }

    /**
     * Whether a request may run: always when no secret is configured, otherwise only when it carries the same secret
     * as a JSON string. Compared in constant time over digests, so neither the content nor the length leaks.
     */
    static boolean accepts(String configured, JsonElement supplied) {
        if (!isConfigured(configured)) {
            return true;
        }

        if (supplied == null
                || !supplied.isJsonPrimitive()
                || !supplied.getAsJsonPrimitive().isString()) {
            return false;
        }

        return MessageDigest.isEqual(digest(configured.trim()), digest(supplied.getAsString()));
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
