package polaris.networking.gameserver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ChannelWorkersTest {

    @Test
    void tasksOfOneChannelRunOneAtATimeInSubmissionOrderOnVirtualThreads() throws Exception {
        ChannelWorkers workers = new ChannelWorkers("test", 4);
        EmbeddedChannel channel = new EmbeddedChannel();
        List<Integer> order = new ArrayList<>();
        AtomicInteger running = new AtomicInteger();
        AtomicInteger overlaps = new AtomicInteger();
        AtomicInteger platformThreads = new AtomicInteger();
        CountDownLatch done = new CountDownLatch(200);
        try {
            Executor executor = workers.forChannel(channel);
            for (int i = 0; i < 200; i++) {
                int task = i;
                executor.execute(() -> {
                    if (running.incrementAndGet() > 1) {
                        overlaps.incrementAndGet();
                    }
                    if (!Thread.currentThread().isVirtual()) {
                        platformThreads.incrementAndGet();
                    }
                    order.add(task);
                    running.decrementAndGet();
                    done.countDown();
                });
            }

            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(0, overlaps.get());
            assertEquals(0, platformThreads.get());
            for (int i = 0; i < 200; i++) {
                assertEquals(i, order.get(i));
            }
        } finally {
            channel.finishAndReleaseAll();
            workers.shutdown(2, TimeUnit.SECONDS);
        }
    }

    @Test
    void parallelismBoundsTheTasksRunningAcrossChannels() throws Exception {
        ChannelWorkers workers = new ChannelWorkers("test", 2);
        List<EmbeddedChannel> channels = new ArrayList<>();
        AtomicInteger running = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        CountDownLatch done = new CountDownLatch(8);
        try {
            for (int i = 0; i < 8; i++) {
                EmbeddedChannel channel = new EmbeddedChannel();
                channels.add(channel);
                workers.forChannel(channel).execute(() -> {
                    peak.accumulateAndGet(running.incrementAndGet(), Math::max);
                    try {
                        Thread.sleep(20);
                    } catch (InterruptedException _) {
                        Thread.currentThread().interrupt();
                    }
                    running.decrementAndGet();
                    done.countDown();
                });
            }

            assertTrue(done.await(5, TimeUnit.SECONDS));
            assertEquals(2, peak.get());
        } finally {
            channels.forEach(EmbeddedChannel::finishAndReleaseAll);
            workers.shutdown(2, TimeUnit.SECONDS);
        }
    }

    @Test
    void aFailingTaskDoesNotStopTheTasksQueuedBehindIt() throws Exception {
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = new EmbeddedChannel();
        CountDownLatch after = new CountDownLatch(1);
        try {
            Executor executor = workers.forChannel(channel);
            executor.execute(() -> {
                throw new IllegalStateException("task failure");
            });
            executor.execute(after::countDown);

            assertTrue(after.await(2, TimeUnit.SECONDS));
        } finally {
            channel.finishAndReleaseAll();
            workers.shutdown(2, TimeUnit.SECONDS);
        }
    }

    @Test
    void aShutDownGroupRefusesNewWork() {
        ChannelWorkers workers = new ChannelWorkers("test", 1);
        EmbeddedChannel channel = new EmbeddedChannel();
        try {
            workers.shutdown(1, TimeUnit.SECONDS);

            assertTrue(workers.isShutdown());
            assertThrows(
                    RejectedExecutionException.class,
                    () -> workers.forChannel(channel).execute(() -> {}));
        } finally {
            channel.finishAndReleaseAll();
        }
    }

    @Test
    void parallelismMustBePositive() {
        assertThrows(IllegalArgumentException.class, () -> new ChannelWorkers("test", 0));
    }
}
