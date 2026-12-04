package polaris.messages.incoming;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every incoming packet handler must load. A static initializer that throws (a duplicate in a {@code Set.of}, a bad
 * pattern) makes the handler throw {@link NoClassDefFoundError} on every packet; that is an Error, which the packet
 * manager does not catch, so Netty closes the player's connection ("1000 Bye"). Loading them all here turns that
 * into a failing build instead.
 */
class HandlerClassInitializationTest {

    @Test
    void everyIncomingHandlerClassInitializes() throws IOException, URISyntaxException {
        Path root = Path.of(MessageHandler.class
                .getProtectionDomain()
                .getCodeSource()
                .getLocation()
                .toURI());
        Path incoming = root.resolve("polaris/messages/incoming");
        List<String> failures = new ArrayList<>();
        int loaded = 0;

        try (Stream<Path> files = Files.walk(incoming)) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".class")).toList()) {
                String name = root.relativize(file)
                        .toString()
                        .replace(java.io.File.separatorChar, '.')
                        .replaceAll("\\.class$", "");
                Class<?> type;

                try {
                    type = Class.forName(name, false, MessageHandler.class.getClassLoader());
                } catch (Throwable error) {
                    continue;
                }

                if (!MessageHandler.class.isAssignableFrom(type) || type == MessageHandler.class) continue;

                try {
                    Class.forName(name, true, MessageHandler.class.getClassLoader());
                    loaded++;
                } catch (Throwable error) {
                    Throwable cause = error.getCause() != null ? error.getCause() : error;

                    // A handler that reads the configuration at load time (CheckPetNameEvent) needs the running
                    // server, where the configuration is loaded before any packet arrives; that is not this bug.
                    if (cause instanceof NullPointerException
                            && String.valueOf(cause.getMessage()).contains("Emulator.getConfig()")) continue;

                    failures.add(name + ": " + cause);
                }
            }
        }

        assertFalse(loaded == 0, "no handler classes were found under " + incoming);
        assertEquals(List.of(), failures);
    }
}
