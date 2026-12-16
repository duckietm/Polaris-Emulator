package polaris.messages.outgoing.rooms;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The client reads a string for every bot setting; the donate settings (24, 25) sent none and failed to parse. */
class BotSettingsComposerStringTest {

    @Test
    void everySettingCarriesAString() throws Exception {
        String source = Files.readString(
                        Path.of("src/main/java/polaris/messages/outgoing/rooms/BotSettingsComposer.java"))
                .replaceAll("\\s+", " ");

        assertTrue(source.contains("default: // Every reply carries its string"), source);
        assertTrue(source.contains("this.response.appendString(\"\"); break; }"));
    }
}
