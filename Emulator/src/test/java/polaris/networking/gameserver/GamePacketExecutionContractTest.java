package polaris.networking.gameserver;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class GamePacketExecutionContractTest {

    @Test
    void tcpAndWebSocketPipelinesHandPacketsToTheSharedPacketWorkers() throws Exception {
        String tcp = source("GameServer.java");
        String webSocket = source("WebSocketChannelInitializer.java");

        assertTrue(
                tcp.contains("GamePacketExecutionGroup.admissionHandler(\"gameMessageHandler\")"),
                "TCP packet reads must run on the packet workers, off the Netty I/O loop");
        assertTrue(
                webSocket.contains("GamePacketExecutionGroup.admissionHandler(\"gameMessageHandler\")"),
                "WebSocket packet reads must run on the shared packet workers");
        assertFalse(tcp.contains("@SuppressWarnings(\"deprecation\")"), "no handler is bound to an executor group");
        assertFalse(
                webSocket.contains("@SuppressWarnings(\"deprecation\")"), "no handler is bound to an executor group");
        assertLatencyProbeOrder(tcp);
        assertLatencyProbeOrder(webSocket);
    }

    @Test
    void gameServerAlwaysShutsDownTheSharedPacketExecutionGroup() throws Exception {
        String tcp = source("GameServer.java");
        int stopMethod = tcp.indexOf("public void stop()");
        int shutdown = tcp.indexOf("GamePacketExecutionGroup.shutdown()", stopMethod);

        assertTrue(stopMethod >= 0);
        assertTrue(shutdown > stopMethod, "the packet executor must stop for TCP-only and WebSocket servers");
    }

    private static String source(String file) throws Exception {
        return Files.readString(Path.of("src/main/java/polaris/networking/gameserver/" + file));
    }

    private static void assertLatencyProbeOrder(String pipelineSource) {
        int marker = pipelineSource.indexOf("new PacketDispatchMarker()");
        int admission = pipelineSource.indexOf("\"packetExecutionAdmission\"");
        int handler = pipelineSource.indexOf("\"gameMessageHandler\", new GameMessageHandler()");

        assertTrue(marker >= 0);
        assertTrue(admission > marker, "dispatch latency must start at the I/O marker, before admission");
        assertTrue(handler > admission, "the packet handler must come right after its admission handler");
    }
}
