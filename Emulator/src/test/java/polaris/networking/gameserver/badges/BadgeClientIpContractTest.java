package polaris.networking.gameserver.badges;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/**
 * The badge API rate-limits per client address. Reading that address from the direct peer gives every client behind
 * a reverse proxy one shared bucket, so it has to come from the same helper the auth endpoints use.
 */
class BadgeClientIpContractTest {

    @Test
    void theBadgeApiRateLimitsAgainstTheSharedClientAddress() throws Exception {
        String source =
                Files.readString(Path.of("src/main/java/polaris/networking/gameserver/badges/BadgeHttpHandler.java"));

        assertTrue(
                source.contains("String ip = AuthHttpUtil.resolveClientIp(ctx, req);"),
                "the badge API must read the client address through AuthHttpUtil");
        assertTrue(source.contains("AuthRateLimiter.tryProbe(ip)"), "that address is what the probe limit counts");
        assertFalse(
                source.contains("private static String resolveClientIp("),
                "a local copy of the helper drifts from the forwarded-header handling the shared one does");
    }

    @Test
    void theSharedHelperHonoursAForwardedHeaderOnlyFromATrustedPeer() throws Exception {
        String source = Files.readString(Path.of("src/main/java/polaris/networking/gameserver/auth/AuthHttpUtil.java"));

        int helper = source.indexOf("public static String resolveClientIp(");
        assertTrue(helper > 0, "the helper is shared across the game server's HTTP handlers");

        int trust = source.indexOf("shouldHonorForwardedHeader(ctx, ipHeader)", helper);
        int forwarded = source.indexOf("resolveForwardedClientIp(", helper);
        assertTrue(trust > helper, "a forwarded header is only read when the direct peer is a trusted proxy");
        assertTrue(forwarded > trust, "the header is parsed after that check, never before");
    }
}
