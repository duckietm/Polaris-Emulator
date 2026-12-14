package polaris.hotel.rooms;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

/** A user who enters a room while another user's load is running waits for that load (issue #1211). */
class RoomLifecycleLoadJoinTest {

    @Test
    void aCallerJoiningASynchronousLoadGetsAFutureThatCompletesWhenTheLoadIsPublished() {
        RoomLifecycle lifecycle = new RoomLifecycle(new Slot());

        RoomLifecycle.LoadAttempt first = lifecycle.beginOrJoinLoad();
        RoomLifecycle.LoadAttempt joining = lifecycle.beginOrJoinLoad();

        assertTrue(first.generation() >= 0L);
        assertNull(first.future());
        assertTrue(joining.generation() < 0L);
        CompletableFuture<Void> waiting = joining.future();
        assertNotNull(waiting, "the joining caller must have the running load to wait on");
        assertFalse(waiting.isDone());
        assertSame(waiting, lifecycle.loadingFuture());

        assertTrue(lifecycle.publishLoad(first.generation(), () -> mock(ScheduledFuture.class)));

        assertTrue(waiting.isDone());
        assertTrue(lifecycle.isLoaded());
        assertNull(lifecycle.loadingFuture());
    }

    @Test
    void aFailedLoadReleasesTheCallersWaitingOnIt() {
        RoomLifecycle lifecycle = new RoomLifecycle(new Slot());
        long generation = lifecycle.beginLoad();
        CompletableFuture<Void> waiting = lifecycle.beginOrJoinLoad().future();

        lifecycle.failLoad(generation);

        assertTrue(waiting.isDone());
        assertFalse(lifecycle.isLoading());
        assertTrue(lifecycle.isPreloaded());
    }

    @Test
    void aLoadInvalidatedByAnUnloadReleasesItsWaitersWhenItEnds() {
        RoomLifecycle lifecycle = new RoomLifecycle(new Slot());
        long generation = lifecycle.beginLoad();
        CompletableFuture<Void> waiting = lifecycle.beginOrJoinLoad().future();

        assertTrue(lifecycle.beginUnload());
        lifecycle.finishUnload();
        assertFalse(waiting.isDone(), "the stale load is still running");

        assertFalse(lifecycle.publishLoad(generation, () -> mock(ScheduledFuture.class)));

        assertTrue(waiting.isDone());
        assertFalse(lifecycle.isLoading());
    }

    @Test
    void aBackgroundLoadIsJoinedThroughTheSameFuture() {
        RoomLifecycle lifecycle = new RoomLifecycle(new Slot());
        List<Runnable> queued = new ArrayList<>();
        AtomicReference<Long> started = new AtomicReference<>();

        lifecycle.startBackgroundLoad(queued::add, started::set);
        CompletableFuture<Void> waiting = lifecycle.beginOrJoinLoad().future();

        assertNotNull(waiting);
        assertFalse(waiting.isDone());
        queued.forEach(Runnable::run);
        assertTrue(lifecycle.publishLoad(started.get(), () -> mock(ScheduledFuture.class)));

        assertTrue(waiting.isDone());
    }

    private static final class Slot implements RoomLifecycle.CycleTaskSlot {
        private ScheduledFuture<?> task;

        @Override
        public ScheduledFuture<?> get() {
            return this.task;
        }

        @Override
        public void set(ScheduledFuture<?> task) {
            this.task = task;
        }
    }
}
