package polaris.messages;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import polaris.Emulator;
import polaris.hotel.gameclients.GameClient;
import polaris.messages.incoming.MessageHandler;

/**
 * A handler class that cannot load (its static initializer threw) is a bug in one packet. It used to escape the
 * packet manager as an Error, reach Netty and close the player's connection on every such packet.
 */
class PacketManagerBrokenHandlerTest {

    @Test
    void aHandlerThatCannotLoadIsLoggedWithoutDisconnectingTheClient() throws Exception {
        PacketManager manager = mock(PacketManager.class, CALLS_REAL_METHODS);
        setField(manager, "incoming", new HashMap<>());
        setField(manager, "callables", new HashMap<>());
        setField(manager, "errorLog", new PacketErrorLogLimiter(60_000));
        manager.registerHandler(987655, BrokenHandler.class);
        GameClient client = mock(GameClient.class);
        boolean originallyShuttingDown = Emulator.isShuttingDown;
        Emulator.isShuttingDown = false;

        try {
            // The first packet fails in the static initializer, every later one with NoClassDefFoundError.
            assertDoesNotThrow(() -> manager.handlePacket(client, new ClientMessage(987655, Unpooled.buffer(0))));
            assertDoesNotThrow(() -> manager.handlePacket(client, new ClientMessage(987655, Unpooled.buffer(0))));
        } finally {
            Emulator.isShuttingDown = originallyShuttingDown;
        }

        verify(client, never()).dispose();
    }

    private static void setField(PacketManager manager, String name, Object value) throws Exception {
        Field field = PacketManager.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(manager, value);
    }

    @NoAuthMessage
    public static final class BrokenHandler extends MessageHandler {

        private static final int BROKEN = Integer.parseInt("not a number");

        @Override
        public void handle() {
            throw new AssertionError("never runs: " + BROKEN);
        }
    }
}
