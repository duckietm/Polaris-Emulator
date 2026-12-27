package polaris.database;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;

class ReadRetryTest {
    /** Close to the overflow of the clock, which has no fixed origin. */
    private final AtomicLong clock = new AtomicLong(Long.MAX_VALUE - 5);

    private final ReadRetry retry = new ReadRetry(this.clock::get);

    @Test
    void theFirstReadIsDueAtOnce() {
        assertTrue(this.retry.isDue());
    }

    @Test
    void aFailedReadWaitsForTheInterval() {
        this.retry.failed();
        assertFalse(this.retry.isDue());

        this.clock.addAndGet(ReadRetry.INTERVAL_NANOS - 1);
        assertFalse(this.retry.isDue());
        this.clock.incrementAndGet();
        assertTrue(this.retry.isDue());

        this.retry.failed();
        assertFalse(this.retry.isDue(), "every failure starts the wait again");
    }
}
