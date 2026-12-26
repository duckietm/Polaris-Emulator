package polaris.database;

import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

/**
 * When a read that failed may be tried again. What it should have read stays unknown until then: it is not empty,
 * and must not be saved over what is stored. Attempts are spaced out, so a database that is down is not asked on
 * every use.
 */
public final class ReadRetry {
    static final long INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(10);

    private final LongSupplier nanoTime;
    private volatile boolean failed;
    private volatile long failedAt;

    public ReadRetry() {
        this(System::nanoTime);
    }

    ReadRetry(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    /** Whether to read now: no attempt has failed yet, or the last one is long enough ago. */
    public boolean isDue() {
        return !this.failed || this.nanoTime.getAsLong() - this.failedAt >= INTERVAL_NANOS;
    }

    /** The attempt failed: the next one waits. */
    public void failed() {
        this.failedAt = this.nanoTime.getAsLong();
        this.failed = true;
    }
}
