package polaris.messages.contracts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class JavaPacketRegistryTest {
    @TempDir
    Path tempDir;

    @Test
    void discoversTheRealEmulatorRegistry() throws IOException {
        JavaPacketRegistry registry = JavaPacketRegistry.discover(Path.of("src/main/java"));

        assertTrue(registry.active().size() > 800);
        assertTrue(registry.active().stream().anyMatch(packet -> packet.header() == 412));
        IllegalArgumentException unknown = assertThrows(
                IllegalArgumentException.class,
                () -> registry.require(JavaPacketRegistry.Direction.SERVER_TO_CLIENT, 84));
        assertEquals("no active server_to_client packet for header 84", unknown.getMessage());
        assertTrue(registry.require(JavaPacketRegistry.Direction.SERVER_TO_CLIENT, 1327)
                .source()
                .endsWith("RoomRemoveRightsListComposer.java"));
        // Both headers of a composer that picks one with a ternary: selector/action and variable/add-on.
        for (int header : new int[] {1434, 2509}) {
            assertTrue(registry.require(JavaPacketRegistry.Direction.SERVER_TO_CLIENT, header)
                    .source()
                    .endsWith("WiredEffectDataComposer.java"));
        }
        for (int header : new int[] {2168, 2955}) {
            assertTrue(registry.require(JavaPacketRegistry.Direction.SERVER_TO_CLIENT, header)
                    .source()
                    .endsWith("WiredExtraDataComposer.java"));
        }
    }

    @Test
    void discoversRegisteredIncomingHandlersAndOutgoingComposers() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming {
                    public static final int OpenEvent = 100;
                    public static final int DeclaredOnlyEvent = 101;
                }
                """);
        write(root, "polaris/messages/outgoing/Outgoing.java", """
                package polaris.messages.outgoing;
                public class Outgoing {
                    public static final int OpenComposer = 200;
                }
                """);
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager {
                    void register() { registerHandler(Incoming.OpenEvent, OpenEvent.class); }
                }
                """);
        Path handler = write(
                root,
                "polaris/messages/incoming/test/OpenEvent.java",
                "package polaris.messages.incoming.test; class OpenEvent {}\n");
        Path composer = write(root, "polaris/messages/outgoing/test/OpenComposer.java", """
                package polaris.messages.outgoing.test;
                class OpenComposer {
                    void compose() { response.init(Outgoing.OpenComposer); }
                }
                """);

        JavaPacketRegistry registry = JavaPacketRegistry.discover(root);

        assertEquals(
                handler,
                registry.require(JavaPacketRegistry.Direction.CLIENT_TO_SERVER, 100)
                        .source());
        assertEquals(
                composer,
                registry.require(JavaPacketRegistry.Direction.SERVER_TO_CLIENT, 200)
                        .source());
        assertTrue(registry.declaredOnly().stream().anyMatch(packet -> packet.header() == 101));
    }

    @Test
    void rejectsDuplicateActiveHeaders() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming {
                    public static final int FirstEvent = 100;
                    public static final int SecondEvent = 100;
                }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager { void register() {
                    registerHandler(Incoming.FirstEvent, FirstEvent.class);
                    registerHandler(Incoming.SecondEvent, SecondEvent.class);
                }}
                """);
        write(
                root,
                "polaris/messages/incoming/test/FirstEvent.java",
                "package polaris.messages.incoming.test; class FirstEvent {}\n");
        write(
                root,
                "polaris/messages/incoming/test/SecondEvent.java",
                "package polaris.messages.incoming.test; class SecondEvent {}\n");

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JavaPacketRegistry.discover(root));

        assertTrue(error.getMessage().contains("duplicate active client_to_server header 100"));
        assertTrue(error.getMessage().contains("FirstEvent"));
        assertTrue(error.getMessage().contains("SecondEvent"));
    }

    @Test
    void rejectsDuplicateDeclaredHeadersThatAreNotExplicitAliases() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming {
                    public static final int ActiveEvent = 100;
                    public static final int StaleEvent = 100;
                }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager { void register() {
                    registerHandler(Incoming.ActiveEvent, ActiveEvent.class);
                }}
                """);
        write(
                root,
                "polaris/messages/incoming/test/ActiveEvent.java",
                "package polaris.messages.incoming.test; class ActiveEvent {}\n");

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JavaPacketRegistry.discover(root));

        assertTrue(error.getMessage().contains("duplicate declared client_to_server header 100"));
        assertTrue(error.getMessage().contains("ActiveEvent"));
        assertTrue(error.getMessage().contains("StaleEvent"));
    }

    @Test
    void acceptsExplicitAliasesForTheSameHeader() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming {
                    public static final int ActiveEvent = 100;
                    public static final int CompatibilityEvent = ActiveEvent;
                }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager { void register() {
                    registerHandler(Incoming.CompatibilityEvent, ActiveEvent.class);
                }}
                """);
        write(
                root,
                "polaris/messages/incoming/test/ActiveEvent.java",
                "package polaris.messages.incoming.test; class ActiveEvent {}\n");

        JavaPacketRegistry registry = JavaPacketRegistry.discover(root);

        assertEquals(
                "CompatibilityEvent",
                registry.require(JavaPacketRegistry.Direction.CLIENT_TO_SERVER, 100)
                        .symbol());
    }

    @Test
    void rejectsNonPositiveHeadersInTheActiveRegistryFiles() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming { public static final int UnsupportedEvent = -1; }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", "package polaris.messages; class PacketManager {}\n");

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JavaPacketRegistry.discover(root));

        assertTrue(error.getMessage().contains("non-positive client_to_server header"));
        assertTrue(error.getMessage().contains("UnsupportedEvent"));
    }

    @Test
    void ignoresQualifiedUnsupportedCompatibilityAliases() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming {
                    public static final int ActiveEvent = 100;
                    @Deprecated
                    public static final int UnsupportedEvent = UnsupportedIncoming.UnsupportedEvent;
                }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager { void register() {
                    registerHandler(Incoming.ActiveEvent, ActiveEvent.class);
                }}
                """);
        write(
                root,
                "polaris/messages/incoming/test/ActiveEvent.java",
                "package polaris.messages.incoming.test; class ActiveEvent {}\n");

        JavaPacketRegistry registry = JavaPacketRegistry.discover(root);

        assertEquals(
                100,
                registry.require(JavaPacketRegistry.Direction.CLIENT_TO_SERVER, 100)
                        .header());
        assertTrue(registry.declaredOnly().stream()
                .noneMatch(packet -> packet.symbol().equals("UnsupportedEvent")));
    }

    @Test
    void rejectsRegistrationsWhoseSourceIsMissing() throws IOException {
        Path root = fixtureRoot();
        write(root, "polaris/messages/incoming/Incoming.java", """
                package polaris.messages.incoming;
                public class Incoming { public static final int MissingEvent = 100; }
                """);
        write(
                root,
                "polaris/messages/outgoing/Outgoing.java",
                "package polaris.messages.outgoing; public class Outgoing {}\n");
        write(root, "polaris/messages/PacketManager.java", """
                package polaris.messages;
                class PacketManager { void register() {
                    registerHandler(Incoming.MissingEvent, MissingEvent.class);
                }}
                """);

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class, () -> JavaPacketRegistry.discover(root));

        assertTrue(error.getMessage().contains("source for MissingEvent is missing"));
    }

    private Path fixtureRoot() throws IOException {
        Path root = tempDir.resolve("src/main/java");
        Files.createDirectories(root);
        return root;
    }

    private static Path write(Path root, String relative, String contents) throws IOException {
        Path path = root.resolve(relative);
        Files.createDirectories(path.getParent());
        Files.writeString(path, contents);
        return path;
    }
}
