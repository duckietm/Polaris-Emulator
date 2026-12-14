package polaris.networking.gameserver.decoders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;
import polaris.hotel.gameclients.GameClient;
import polaris.messages.ClientMessage;
import polaris.messages.incoming.Incoming;
import polaris.networking.gameserver.GameServerAttributes;

/** A client flooding past the packet limits was only ever dropped; past the drop limit its connection is closed. */
class GameMessageRateLimitDisconnectTest {

    private static boolean floodStaysOpen(int disconnectAfter, int packets) {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getInt(anyString(), anyInt())).thenAnswer(i -> i.getArgument(1));
        when(config.getInt("packet.rate.limit.disconnect_after", 200)).thenReturn(disconnectAfter);

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS)) {
            emulator.when(Emulator::getConfig).thenReturn(config);
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_000);

            EmbeddedChannel channel = new EmbeddedChannel(new GameMessageRateLimit());
            GameClient client = new GameClient(channel);
            client.lastPacketCounterCleared = 1_000;
            channel.attr(GameServerAttributes.CLIENT).set(client);

            for (int i = 0; i < packets && channel.isOpen(); i++) {
                channel.writeInbound(new ClientMessage(1, Unpooled.buffer(0)));
            }
            boolean open = channel.isOpen();
            channel.finishAndReleaseAll();
            return open;
        }
    }

    /** After a login burst past the global limit, the room's heightmap request must still get through. */
    @Test
    void roomEntryPacketsPassAfterTheGlobalLimit() {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getInt(anyString(), anyInt())).thenAnswer(i -> i.getArgument(1));

        try (MockedStatic<Emulator> emulator = mockStatic(Emulator.class, RETURNS_DEEP_STUBS)) {
            emulator.when(Emulator::getConfig).thenReturn(config);
            emulator.when(Emulator::getIntUnixTimestamp).thenReturn(1_000);

            EmbeddedChannel channel = new EmbeddedChannel(new GameMessageRateLimit());
            GameClient client = new GameClient(channel);
            client.lastPacketCounterCleared = 1_000;
            channel.attr(GameServerAttributes.CLIENT).set(client);

            // 60 different packets, 10 each of ids 100..105: past the global limit of 50.
            for (int id = 100; id < 106; id++) {
                for (int i = 0; i < 10; i++) {
                    channel.writeInbound(new ClientMessage(id, Unpooled.buffer(0)));
                }
            }
            channel.inboundMessages().clear();

            channel.writeInbound(new ClientMessage(999, Unpooled.buffer(0)));
            assertTrue(channel.inboundMessages().isEmpty(), "an ordinary packet is dropped");

            channel.writeInbound(new ClientMessage(Incoming.RequestHeightmapEvent, Unpooled.buffer(0)));
            ClientMessage passed = channel.readInbound();
            assertTrue(passed != null && passed.getMessageId() == Incoming.RequestHeightmapEvent);
            passed.release();
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void aFloodPastTheDropLimitClosesTheConnection() {
        assertFalse(floodStaysOpen(20, 100));
    }

    @Test
    void dropsBelowTheLimitKeepTheConnection() {
        assertTrue(floodStaysOpen(200, 100));
    }

    @Test
    void zeroNeverCloses() {
        assertTrue(floodStaysOpen(0, 300));
    }
}
