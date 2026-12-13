package polaris.networking.gameserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.handler.codec.http.DefaultFullHttpRequest;
import io.netty.handler.codec.http.FullHttpResponse;
import io.netty.handler.codec.http.HttpHeaderNames;
import io.netty.handler.codec.http.HttpMethod;
import io.netty.handler.codec.http.HttpResponseStatus;
import io.netty.handler.codec.http.HttpVersion;
import io.netty.util.ReferenceCountUtil;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import polaris.messages.ClientMessage;
import polaris.monitoring.ExecutionBackpressureMetrics;
import polaris.monitoring.PacketDispatchLatencyMetrics;
import polaris.networking.gameserver.decoders.PacketDispatchMarker;

class ExecutionAdmissionHandlerTest {

    @Test
    void packetLanePausesAndResumesWithoutDroppingQueuedMessages() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        List<Integer> handled = new CopyOnWriteArrayList<>();
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel =
                packetChannel(controller, metrics, 2_000, 2, workers, firstStarted, releaseFirst, handled);
        try {
            channel.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            channel.writeInbound(message(2));

            assertTrue(channel.isActive());
            assertFalse(channel.config().isAutoRead());
            assertEquals(1, metrics.snapshot().activePauses());

            releaseFirst.countDown();
            await(channel, () -> handled.size() == 2 && channel.config().isAutoRead());

            assertEquals(List.of(1, 2), handled);
            assertTrue(channel.isActive());
            assertTrue(channel.config().isAutoRead());
            assertEquals(0, metrics.snapshot().activePauses());
            assertEquals(1, metrics.snapshot().resumes());
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void packetReadRunsOnAVirtualWorkerAndRecordsItsDispatchLatency() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(4, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        PacketDispatchLatencyMetrics.snapshot();
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        AtomicBoolean virtual = new AtomicBoolean();
        CountDownLatch handled = new CountDownLatch(1);
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline().addLast("marker", new PacketDispatchMarker());
        channel.pipeline()
                .addLast(
                        "admission",
                        ExecutionAdmissionHandler.forGamePackets(
                                "target", workers, controller, metrics, 1, 0, 1, 2_000));
        channel.pipeline().addLast("target", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                virtual.set(Thread.currentThread().isVirtual());
                ReferenceCountUtil.release(msg);
                handled.countDown();
            }
        });
        try {
            channel.writeInbound(message(1));

            assertTrue(handled.await(2, TimeUnit.SECONDS));
            assertTrue(virtual.get());
            await(channel, () -> controller.snapshot().inFlight() == 0);
            assertEquals(1, PacketDispatchLatencyMetrics.snapshot().samples());
        } finally {
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void aFailedReadReachesTheTargetsExceptionHandlerAndReleasesTheAdmission() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        CountDownLatch caught = new CountDownLatch(1);
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline()
                .addLast(
                        "admission",
                        ExecutionAdmissionHandler.forGamePackets(
                                "target", workers, controller, metrics, 1, 0, 1, 2_000));
        channel.pipeline().addLast("target", new ChannelInboundHandlerAdapter() {
            @Override
            public void channelRead(ChannelHandlerContext ctx, Object msg) {
                ReferenceCountUtil.release(msg);
                throw new IllegalStateException("read failure");
            }

            @Override
            public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
                caught.countDown();
            }
        });
        try {
            channel.writeInbound(message(1));

            assertTrue(caught.await(2, TimeUnit.SECONDS));
            await(channel, () -> controller.snapshot().inFlight() == 0);
        } finally {
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void sustainedPacketCongestionDisconnectsAfterTheConfiguredDeadline() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = packetChannel(
                controller, metrics, 40, 2, workers, firstStarted, releaseFirst, new CopyOnWriteArrayList<>());
        try {
            channel.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            channel.writeInbound(message(2));

            Thread.sleep(60);
            channel.runScheduledPendingTasks();
            channel.runPendingTasks();

            assertFalse(channel.isActive());
            assertEquals(1, metrics.snapshot().timeoutDisconnects());
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void exceedingThePerConnectionPendingLimitClosesAndReleasesMessages() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = packetChannel(
                controller, metrics, 2_000, 1, workers, firstStarted, releaseFirst, new CopyOnWriteArrayList<>());
        ClientMessage queued = message(2);
        ClientMessage overflow = message(3);
        try {
            channel.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            channel.writeInbound(queued);
            channel.writeInbound(overflow);
            channel.runPendingTasks();

            assertFalse(channel.isActive());
            assertEquals(0, queued.getBuffer().refCnt());
            assertEquals(0, overflow.getBuffer().refCnt());
            assertEquals(1, metrics.snapshot().overflowDisconnects());
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void closingAPausedConnectionReleasesItsPendingMessagesAndWaiter() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = packetChannel(
                controller, metrics, 2_000, 2, workers, firstStarted, releaseFirst, new CopyOnWriteArrayList<>());
        ClientMessage queued = message(2);
        try {
            channel.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            channel.writeInbound(queued);

            channel.close().syncUninterruptibly();
            channel.runPendingTasks();

            assertEquals(0, queued.getBuffer().refCnt());
            assertEquals(0, metrics.snapshot().activePauses());
            assertEquals(0, controller.snapshot().waitingConnections());
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void missingDispatchTargetClosesAndReleasesTheAdmission() {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = new EmbeddedChannel(
                ExecutionAdmissionHandler.forGamePackets("missing", workers, controller, metrics, 1, 0, 1, 2_000));
        ClientMessage message = message(1);
        try {
            channel.writeInbound(message);
            channel.runPendingTasks();

            assertFalse(channel.isActive());
            assertEquals(0, message.getBuffer().refCnt());
            assertEquals(0, controller.snapshot().inFlight());
            assertEquals(1, metrics.snapshot().dispatchFailures());
        } finally {
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void observeModeRecordsPressureWithoutPausingTheConnection() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.OBSERVE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        List<Integer> handled = new CopyOnWriteArrayList<>();
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel =
                packetChannel(controller, metrics, 2_000, 1, workers, firstStarted, releaseFirst, handled);
        try {
            channel.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            channel.writeInbound(message(2));

            assertTrue(channel.isActive());
            assertTrue(channel.config().isAutoRead());
            assertEquals(1, controller.snapshot().wouldThrottle());

            releaseFirst.countDown();
            await(channel, () -> handled.size() == 2);
            assertEquals(List.of(1, 2), handled);
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void sharedCapacityServesAnOlderWaitingConnectionBeforeTheReleasingConnection() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("packet");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        List<Integer> handled = new CopyOnWriteArrayList<>();
        ChannelWorkers workers = new ChannelWorkers("test", 2);
        EmbeddedChannel first =
                packetChannel(controller, metrics, 2_000, 2, workers, firstStarted, releaseFirst, handled);
        EmbeddedChannel second = packetChannel(
                controller, metrics, 2_000, 2, workers, new CountDownLatch(1), new CountDownLatch(0), handled);
        try {
            first.writeInbound(message(1));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            second.writeInbound(message(100));
            first.writeInbound(message(2));

            releaseFirst.countDown();
            awaitBoth(first, second, () -> handled.size() == 3);

            assertEquals(List.of(1, 100, 2), handled);
        } finally {
            releaseFirst.countDown();
            first.finishAndReleaseAll();
            second.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    @Test
    void saturatedHttpLaneReturnsRetryableServiceUnavailable() throws Exception {
        ExecutionCapacityController controller =
                new ExecutionCapacityController(1, 0, ExecutionCapacityController.Mode.ENFORCE);
        ExecutionBackpressureMetrics metrics = new ExecutionBackpressureMetrics("http");
        CountDownLatch releaseFirst = new CountDownLatch(1);
        CountDownLatch firstStarted = new CountDownLatch(1);
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline()
                .addLast(
                        "admission", ExecutionAdmissionHandler.forBlockingHttp("target", workers, controller, metrics));
        channel.pipeline().addLast("target", new BlockingHandler(firstStarted, releaseFirst));
        try {
            channel.writeInbound(request("/first"));
            assertTrue(firstStarted.await(2, TimeUnit.SECONDS));
            DefaultFullHttpRequest rejected = request("/second");
            channel.writeInbound(rejected);
            channel.runPendingTasks();

            FullHttpResponse response = channel.readOutbound();
            assertEquals(HttpResponseStatus.SERVICE_UNAVAILABLE, response.status());
            assertEquals("1", response.headers().get(HttpHeaderNames.RETRY_AFTER));
            assertEquals(0, rejected.refCnt());
            assertEquals(1, metrics.snapshot().httpRejections());
            ReferenceCountUtil.release(response);
        } finally {
            releaseFirst.countDown();
            channel.finishAndReleaseAll();
            workers.shutdown(0, TimeUnit.SECONDS);
        }
    }

    private static EmbeddedChannel packetChannel(
            ExecutionCapacityController controller,
            ExecutionBackpressureMetrics metrics,
            long timeoutMillis,
            int pendingCapacity,
            ChannelWorkers workers,
            CountDownLatch firstStarted,
            CountDownLatch releaseFirst,
            List<Integer> handled) {
        EmbeddedChannel channel = new EmbeddedChannel();
        channel.pipeline()
                .addLast(
                        "admission",
                        ExecutionAdmissionHandler.forGamePackets(
                                "target", workers, controller, metrics, 1, 0, pendingCapacity, timeoutMillis));
        channel.pipeline().addLast("target", new PacketHandler(firstStarted, releaseFirst, handled));
        return channel;
    }

    private static ClientMessage message(int id) {
        return new ClientMessage(id, Unpooled.buffer(1).writeByte(id));
    }

    private static DefaultFullHttpRequest request(String path) {
        return new DefaultFullHttpRequest(HttpVersion.HTTP_1_1, HttpMethod.GET, path);
    }

    private static void await(EmbeddedChannel channel, Condition condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!condition.satisfied() && System.nanoTime() < deadline) {
            channel.runPendingTasks();
            channel.runScheduledPendingTasks();
            Thread.sleep(5);
        }
        assertTrue(condition.satisfied(), "condition was not satisfied before the deadline");
    }

    private static void awaitBoth(EmbeddedChannel first, EmbeddedChannel second, Condition condition) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(2);
        while (!condition.satisfied() && System.nanoTime() < deadline) {
            first.runPendingTasks();
            first.runScheduledPendingTasks();
            second.runPendingTasks();
            second.runScheduledPendingTasks();
            Thread.sleep(5);
        }
        assertTrue(condition.satisfied(), "condition was not satisfied before the deadline");
    }

    private interface Condition {
        boolean satisfied();
    }

    private static final class PacketHandler extends ChannelInboundHandlerAdapter {
        private final CountDownLatch firstStarted;
        private final CountDownLatch releaseFirst;
        private final List<Integer> handled;

        private PacketHandler(CountDownLatch firstStarted, CountDownLatch releaseFirst, List<Integer> handled) {
            this.firstStarted = firstStarted;
            this.releaseFirst = releaseFirst;
            this.handled = handled;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            ClientMessage message = (ClientMessage) msg;
            try {
                if (this.handled.isEmpty()) {
                    this.firstStarted.countDown();
                    this.releaseFirst.await(2, TimeUnit.SECONDS);
                }
                this.handled.add(message.getMessageId());
            } finally {
                message.release();
            }
        }
    }

    private static final class BlockingHandler extends ChannelInboundHandlerAdapter {
        private final CountDownLatch started;
        private final CountDownLatch release;

        private BlockingHandler(CountDownLatch started, CountDownLatch release) {
            this.started = started;
            this.release = release;
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) throws Exception {
            try {
                this.started.countDown();
                this.release.await(2, TimeUnit.SECONDS);
            } finally {
                ReferenceCountUtil.release(msg);
            }
        }
    }
}
