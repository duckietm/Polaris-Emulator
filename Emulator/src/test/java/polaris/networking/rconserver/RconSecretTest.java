package polaris.networking.rconserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.gson.JsonNull;
import com.google.gson.JsonPrimitive;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.embedded.EmbeddedChannel;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import polaris.Emulator;
import polaris.core.ConfigurationManager;

/** The RCON listener's shared secret and its list of switched-off commands. */
class RconSecretTest {

    @Test
    void withoutASecretEveryRequestIsAccepted() {
        assertTrue(RconSecret.accepts("", null));
        assertTrue(RconSecret.accepts(null, new JsonPrimitive("anything")));
        assertTrue(RconSecret.accepts("   ", null));
    }

    @Test
    void withASecretOnlyTheSameStringIsAccepted() {
        String secret = "a-long-random-rcon-secret-value";

        assertTrue(RconSecret.accepts(secret, new JsonPrimitive(secret)));
        assertTrue(RconSecret.accepts("  " + secret + "\n", new JsonPrimitive(secret)), "config whitespace trimmed");
        assertFalse(RconSecret.accepts(secret, null));
        assertFalse(RconSecret.accepts(secret, JsonNull.INSTANCE));
        assertFalse(RconSecret.accepts(secret, new JsonPrimitive("")));
        assertFalse(RconSecret.accepts(secret, new JsonPrimitive(secret + "x")));
        assertFalse(RconSecret.accepts(secret, new JsonPrimitive(secret.toUpperCase())));
        assertFalse(RconSecret.accepts("12345", new JsonPrimitive(12345)), "a number is not the secret string");
    }

    @Test
    void disabledCommandsAreMatchedByKeyIgnoringCaseAndSpaces() {
        assertTrue(RCONServer.isDisabled("executecommand", "executecommand;setrank"));
        assertTrue(RCONServer.isDisabled("SetRank", " executecommand , setrank "));
        assertFalse(RCONServer.isDisabled("givecredits", "executecommand;setrank"));
        assertFalse(RCONServer.isDisabled("givecredits", ""));
        assertFalse(RCONServer.isDisabled("givecredits", null));
    }

    private static MockedStatic<Emulator> emulator(String secret, RCONServer server) {
        ConfigurationManager config = mock(ConfigurationManager.class);
        when(config.getInt(eq("rcon.max_payload_bytes"), anyInt())).thenReturn(64 * 1024);
        when(config.getValue(eq("rcon.secret"), anyString())).thenReturn(secret);
        MockedStatic<Emulator> emulator = mockStatic(Emulator.class);
        emulator.when(Emulator::getConfig).thenReturn(config);
        emulator.when(Emulator::getRconServer).thenReturn(server);
        return emulator;
    }

    private static String send(String request) {
        EmbeddedChannel channel = new EmbeddedChannel(RCONServerHandler.framer(), new RCONServerHandler());
        channel.writeInbound(Unpooled.copiedBuffer(request, StandardCharsets.UTF_8));
        ByteBuf out = channel.readOutbound();
        try {
            return out.toString(StandardCharsets.UTF_8);
        } finally {
            out.release();
        }
    }

    private static RCONServer server() throws Exception {
        RCONServer server = mock(RCONServer.class);
        server.allowedAdresses = List.of("embedded");
        when(server.handle(any(ChannelHandlerContext.class), anyString(), anyString()))
                .thenReturn("{\"status\":0}");
        return server;
    }

    @Test
    void aRequestWithoutTheSecretNeverRunsItsCommand() throws Exception {
        RCONServer server = server();
        try (MockedStatic<Emulator> ignored = emulator("a-long-random-rcon-secret-value", server)) {
            String response = send("{\"key\":\"givecredits\",\"data\":{\"user_id\":1,\"credits\":5}}");

            assertTrue(response.contains("unauthorized"), response);
            verify(server, never()).handle(any(ChannelHandlerContext.class), anyString(), anyString());
        }
    }

    @Test
    void aRequestWithAWrongSecretNeverRunsItsCommand() throws Exception {
        RCONServer server = server();
        try (MockedStatic<Emulator> ignored = emulator("a-long-random-rcon-secret-value", server)) {
            String response =
                    send("{\"key\":\"givecredits\",\"secret\":\"guess\",\"data\":{\"user_id\":1,\"credits\":5}}");

            assertTrue(response.contains("unauthorized"), response);
            verify(server, never()).handle(any(ChannelHandlerContext.class), anyString(), anyString());
        }
    }

    @Test
    void aRequestWithTheSecretRuns() throws Exception {
        RCONServer server = server();
        try (MockedStatic<Emulator> ignored = emulator("a-long-random-rcon-secret-value", server)) {
            String response = send("{\"key\":\"givecredits\",\"secret\":\"a-long-random-rcon-secret-value\","
                    + "\"data\":{\"user_id\":1,\"credits\":5}}");

            assertEquals("{\"status\":0}", response);
            verify(server).handle(any(ChannelHandlerContext.class), eq("givecredits"), anyString());
        }
    }
}
