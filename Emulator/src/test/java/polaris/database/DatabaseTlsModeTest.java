package polaris.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class DatabaseTlsModeTest {

    @Test
    void autoTurnsTlsOffForADatabaseOnThisMachine() {
        assertEquals("disable", DatabaseTlsMode.resolve("auto", "localhost", ""));
        assertEquals("disable", DatabaseTlsMode.resolve("auto", "127.0.0.1", ""));
        assertEquals("disable", DatabaseTlsMode.resolve("auto", "::1", ""));
        assertEquals("disable", DatabaseTlsMode.resolve("", "LOCALHOST", null));
    }

    @Test
    void autoVerifiesTheCertificateOfARemoteDatabase() {
        assertEquals("verify-full", DatabaseTlsMode.resolve("auto", "db.example.org", ""));
        assertEquals("verify-full", DatabaseTlsMode.resolve(null, "10.0.0.5", "?useUnicode=true"));
    }

    @Test
    void anExplicitModeIsKept() {
        assertEquals("disable", DatabaseTlsMode.resolve("disable", "db.example.org", ""));
        assertEquals("trust", DatabaseTlsMode.resolve(" Trust ", "db.example.org", ""));
        assertEquals("verify-ca", DatabaseTlsMode.resolve("verify-ca", "localhost", ""));
    }

    @Test
    void anUnknownModeIsReadAsAuto() {
        assertFalse(DatabaseTlsMode.isKnown("on"));
        assertTrue(DatabaseTlsMode.isKnown("AUTO"));
        assertTrue(DatabaseTlsMode.isKnown(""));
        assertEquals("disable", DatabaseTlsMode.resolve("on", "localhost", ""));
    }

    @Test
    void dbParamsThatSetTlsWin() {
        assertNull(DatabaseTlsMode.resolve("disable", "localhost", "?sslMode=verify-full"));
        assertNull(DatabaseTlsMode.resolve("auto", "db.example.org", "?useSsl=true&trustServerCertificate=true"));
    }
}
