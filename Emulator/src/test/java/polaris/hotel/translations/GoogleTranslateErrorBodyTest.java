package polaris.hotel.translations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.Test;

/** An error body that is not JSON (Google's HTML page for a 429) used to fail with "stream is closed". */
class GoogleTranslateErrorBodyTest {

    @Test
    void aJsonErrorGivesItsMessage() {
        assertEquals(
                "Quota exceeded",
                GoogleTranslateManager.errorMessageFromBody(
                        "{\"error\":{\"code\":429,\"message\":\"Quota exceeded\"}}"));
    }

    @Test
    void anHtmlPageGivesNoMessage() {
        assertNull(GoogleTranslateManager.errorMessageFromBody("<html><body>Too Many Requests</body></html>"));
    }

    @Test
    void anEmptyOrOtherBodyGivesNoMessage() {
        assertNull(GoogleTranslateManager.errorMessageFromBody(""));
        assertNull(GoogleTranslateManager.errorMessageFromBody(null));
        assertNull(GoogleTranslateManager.errorMessageFromBody("{\"error\":\"plain\"}"));
        assertNull(GoogleTranslateManager.errorMessageFromBody("[1,2]"));
    }
}
