package polaris.networking.gameserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.MultiThreadIoEventLoopGroup;
import io.netty.channel.nio.NioIoHandler;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.handler.codec.http.EmptyHttpHeaders;
import io.netty.handler.codec.http.websocketx.WebSocketServerProtocolHandler;
import io.netty.util.concurrent.EventExecutor;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import polaris.Emulator;
import polaris.core.ConfigurationManager;

class WebSocketHttpOffloadTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void pipelineHandlersStayOnTheSocketEventLoop() throws Exception {
        Field configField = Emulator.class.getDeclaredField("config");
        configField.setAccessible(true);
        Object previousConfig = configField.get(null);
        Path configFile = this.temporaryDirectory.resolve("config.ini");
        Files.writeString(
                configFile,
                "nitro.secure.master_key=test-key\n"
                        + "nitro.secure.assets.enabled=true\n"
                        + "crypto.ws.enabled=false\n");
        configField.set(null, new ConfigurationManager(configFile.toString()));

        // The event loop group is shut down in the finally block.
        @SuppressWarnings("resource")
        EventLoopGroup eventLoops = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        NioSocketChannel channel = new NioSocketChannel();
        try {
            eventLoops.register(channel).syncUninterruptibly();
            channel.eventLoop()
                    .submit(() -> new WebSocketChannelInitializer().initChannel(channel))
                    .syncUninterruptibly();

            // Every handler stays on the socket event loop; the admission handlers run the blocking reads
            // on the HTTP and packet workers instead of binding the handlers to an executor group.
            EventExecutor socketExecutor = channel.eventLoop();
            for (String handler : List.of(
                    "blockingHttpAdmissionAssets",
                    "nitroSecureAssetHandler",
                    "blockingHttpAdmissionCms",
                    "cmsApiHandler",
                    "packetExecutionAdmission",
                    "gameMessageHandler",
                    "badgeHttpHandler",
                    "badgeLeaderboardHttpHandler",
                    "emuStatsHttpHandler",
                    "wsHttpHandler",
                    "nitroSecureApiHandler",
                    "authHttpHandler")) {
                assertSame(socketExecutor, awaitPresent(channel, handler).executor(), handler);
            }
        } finally {
            channel.close().syncUninterruptibly();
            eventLoops.shutdownGracefully().syncUninterruptibly();
            BlockingHttpExecutionGroup.shutdown();
            configField.set(null, previousConfig);
        }
    }

    @Test
    void httpHandlersAreRemovedAfterTheWebSocketUpgrade() throws Exception {
        Field configField = Emulator.class.getDeclaredField("config");
        configField.setAccessible(true);
        Object previousConfig = configField.get(null);
        Path configFile = this.temporaryDirectory.resolve("config.ini");
        Files.writeString(
                configFile,
                "nitro.secure.master_key=test-key\n"
                        + "nitro.secure.assets.enabled=true\n"
                        + "crypto.ws.enabled=false\n");
        configField.set(null, new ConfigurationManager(configFile.toString()));

        // The event loop group is shut down in the finally block.
        @SuppressWarnings("resource")
        EventLoopGroup eventLoops = new MultiThreadIoEventLoopGroup(1, NioIoHandler.newFactory());
        NioSocketChannel channel = new NioSocketChannel();
        try {
            eventLoops.register(channel).syncUninterruptibly();
            channel.eventLoop()
                    .submit(() -> new WebSocketChannelInitializer().initChannel(channel))
                    .syncUninterruptibly();

            channel.eventLoop()
                    .submit(() -> channel.pipeline()
                            .fireUserEventTriggered(new WebSocketServerProtocolHandler.HandshakeComplete(
                                    "/", EmptyHttpHeaders.INSTANCE, null)))
                    .syncUninterruptibly();

            awaitRemoved(channel, "nitroSecureAssetHandler");
            awaitRemoved(channel, "blockingHttpAdmissionAssets");
            awaitRemoved(channel, "blockingHttpAdmissionCms");
            awaitRemoved(channel, "blockingHttpAdmissionBadge");
            awaitRemoved(channel, "blockingHttpAdmissionBadgeLeaderboard");
            awaitRemoved(channel, "blockingHttpAdmissionStats");
            awaitRemoved(channel, "nitroSecureApiHandler");
            awaitRemoved(channel, "blockingHttpAdmissionApi");
            awaitRemoved(channel, "httpReadTimeout");
            awaitRemoved(channel, "httpConnectionLimit");
            awaitRemoved(channel, "authHttpHandler");
            awaitRemoved(channel, "cmsApiHandler");
            awaitRemoved(channel, "badgeHttpHandler");
            awaitRemoved(channel, "badgeLeaderboardHttpHandler");
            awaitRemoved(channel, "emuStatsHttpHandler");
            awaitRemoved(channel, "pluginClientHttpHandler");
            assertNotNull(channel.pipeline().context("wsCodec"));
        } finally {
            channel.close().syncUninterruptibly();
            eventLoops.shutdownGracefully().syncUninterruptibly();
            BlockingHttpExecutionGroup.shutdown();
            configField.set(null, previousConfig);
        }
    }

    private static void awaitRemoved(NioSocketChannel channel, String handlerName) throws InterruptedException {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
        while (channel.pipeline().context(handlerName) != null) {
            if (System.nanoTime() > deadline) {
                break;
            }
            Thread.sleep(5);
        }
        assertNull(channel.pipeline().context(handlerName));
    }

    private static ChannelHandlerContext awaitPresent(NioSocketChannel channel, String handlerName)
            throws InterruptedException {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
        ChannelHandlerContext context;
        while ((context = channel.pipeline().context(handlerName)) == null && System.nanoTime() <= deadline) {
            Thread.sleep(5);
        }
        assertNotNull(context, () -> "Missing pipeline handler: " + handlerName);
        return context;
    }

    @Test
    void blockingHttpWorkerCountUsesTheConfiguredValue() {
        BlockingHttpExecutionGroup.shutdown();
        try {
            assertEquals(3, BlockingHttpExecutionGroup.get(3).parallelism());
        } finally {
            BlockingHttpExecutionGroup.shutdown();
        }
    }
}
