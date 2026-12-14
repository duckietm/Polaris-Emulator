package polaris.messages.rcon;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class RconCurrencyGrantFailureTest {
    @Test
    void aFailedOfflineGrantStopsBeforeAnsweringOffline() throws Exception {
        for (String command : new String[] {"GiveCredits", "GivePixels", "GivePoints"}) {
            String source = Files.readString(Path.of("src/main/java/polaris/messages/rcon/" + command + ".java"));
            int failure = source.indexOf("this.status = RCONMessage.SYSTEM_ERROR;");
            int offline = source.indexOf("this.message = \"offline\";", failure);

            assertTrue(failure > 0, command);
            String handler = source.substring(failure, offline);
            assertTrue(handler.contains("this.message = \"economy ledger failed\";"), command);
            assertTrue(handler.contains("return;"), command + " must not answer \"offline\" after a ledger failure");
        }
    }
}
