package polaris.database;

import java.util.Locale;
import java.util.Set;

/**
 * Chooses the driver's {@code sslMode} for the hotel database. A database on this machine needs no TLS, so
 * {@code auto} turns it off there and asks for a verified certificate everywhere else. An {@code sslMode} written in
 * {@code db.params} is the operator's choice and wins over {@code db.ssl.mode}.
 */
final class DatabaseTlsMode {
    static final String KEY = "db.ssl.mode";
    static final String AUTO = "auto";
    static final String DISABLE = "disable";
    static final String VERIFY_FULL = "verify-full";

    private static final Set<String> DRIVER_MODES = Set.of(DISABLE, "trust", "verify-ca", VERIFY_FULL);
    private static final Set<String> LOOPBACK_HOSTS = Set.of("localhost", "::1", "[::1]", "0:0:0:0:0:0:0:1");

    private DatabaseTlsMode() {}

    /** Returns the mode to hand the driver, or {@code null} when {@code db.params} already sets one. */
    static String resolve(String configured, String hostname, String params) {
        if (setsTlsItself(params)) {
            return null;
        }
        String mode = configured == null ? "" : configured.trim().toLowerCase(Locale.ROOT);
        if (DRIVER_MODES.contains(mode)) {
            return mode;
        }
        return isLoopback(hostname) ? DISABLE : VERIFY_FULL;
    }

    /** Whether {@code configured} is a value this key accepts; anything else is read as {@code auto}. */
    static boolean isKnown(String configured) {
        String mode = configured == null ? "" : configured.trim().toLowerCase(Locale.ROOT);
        return mode.isEmpty() || AUTO.equals(mode) || DRIVER_MODES.contains(mode);
    }

    static boolean isLoopback(String hostname) {
        String host = hostname == null ? "" : hostname.trim().toLowerCase(Locale.ROOT);
        return host.isEmpty() || LOOPBACK_HOSTS.contains(host) || host.startsWith("127.");
    }

    private static boolean setsTlsItself(String params) {
        if (params == null) {
            return false;
        }
        String lower = params.toLowerCase(Locale.ROOT);
        return lower.contains("sslmode=") || lower.contains("usessl=");
    }
}
