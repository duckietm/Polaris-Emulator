package polaris.networking.gameserver;

import io.netty.channel.Channel;
import io.netty.util.Attribute;
import io.netty.util.AttributeKey;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Runs the blocking part of a channel's pipeline on virtual threads, off the Netty I/O loop.
 *
 * <p>Work for one channel runs one task at a time, in the order it was submitted: the guarantee a handler bound
 * to an {@code EventExecutorGroup} had. Across all channels at most {@code parallelism} tasks run at once, so the
 * configured thread count still bounds the load on the database and the game.
 */
final class ChannelWorkers {
    private static final Logger LOGGER = LoggerFactory.getLogger(ChannelWorkers.class);
    private static final AtomicLong INSTANCES = new AtomicLong();

    private final String name;
    private final int parallelism;
    private final AttributeKey<SerialQueue> queueKey;
    private final ExecutorService threads;
    private final Semaphore permits;

    ChannelWorkers(String name, int parallelism) {
        if (parallelism <= 0) {
            throw new IllegalArgumentException("Worker parallelism must be positive");
        }
        this.name = name;
        this.parallelism = parallelism;
        // One key per instance: a channel that outlives a restarted group never reuses a queue of the old one.
        this.queueKey = AttributeKey.newInstance(name + "Queue#" + INSTANCES.incrementAndGet());
        this.threads = Executors.newThreadPerTaskExecutor(
                Thread.ofVirtual().name(name + "-", 0).factory());
        // Fair, so a channel with a backlog cannot keep the permits from the others.
        this.permits = new Semaphore(parallelism, true);
    }

    /** The serial executor of {@code channel}: its tasks never overlap and run in submission order. */
    Executor forChannel(Channel channel) {
        Attribute<SerialQueue> attribute = channel.attr(this.queueKey);
        SerialQueue queue = attribute.get();
        if (queue == null) {
            SerialQueue created = new SerialQueue();
            queue = attribute.setIfAbsent(created);
            if (queue == null) {
                queue = created;
            }
        }
        return queue;
    }

    int parallelism() {
        return this.parallelism;
    }

    boolean isShutdown() {
        return this.threads.isShutdown();
    }

    /** Refuses new work and waits up to {@code timeout} for the running and queued tasks. */
    void shutdown(long timeout, TimeUnit unit) {
        this.threads.shutdown();
        try {
            if (!this.threads.awaitTermination(timeout, unit)) {
                this.threads.shutdownNow();
            }
        } catch (InterruptedException _) {
            this.threads.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }

    private final class SerialQueue implements Executor {
        private final Queue<Runnable> tasks = new ConcurrentLinkedQueue<>();
        private final AtomicBoolean draining = new AtomicBoolean();

        @Override
        public void execute(Runnable task) {
            if (ChannelWorkers.this.threads.isShutdown()) {
                throw new RejectedExecutionException(ChannelWorkers.this.name + " workers are shut down");
            }
            this.tasks.add(task);
            if (this.draining.compareAndSet(false, true)) {
                try {
                    ChannelWorkers.this.threads.execute(this::drain);
                } catch (RejectedExecutionException e) {
                    this.tasks.remove(task);
                    this.draining.set(false);
                    throw e;
                }
            }
        }

        private void drain() {
            do {
                Runnable task;
                while ((task = this.tasks.poll()) != null) {
                    run(task);
                }
                this.draining.set(false);
            } while (!this.tasks.isEmpty() && this.draining.compareAndSet(false, true));
        }

        private void run(Runnable task) {
            ChannelWorkers.this.permits.acquireUninterruptibly();
            try {
                task.run();
            } catch (Throwable t) {
                LOGGER.error("{} task failed", ChannelWorkers.this.name, t);
            } finally {
                ChannelWorkers.this.permits.release();
            }
        }
    }
}
