package polaris.database;

import java.lang.reflect.Field;

/** Lets a test pass the wait of a {@link ReadRetry} without waiting. */
public final class ReadRetries {
    private ReadRetries() {}

    public static void elapse(ReadRetry retry) throws ReflectiveOperationException {
        Field failedAt = ReadRetry.class.getDeclaredField("failedAt");
        failedAt.setAccessible(true);
        failedAt.setLong(retry, System.nanoTime() - ReadRetry.INTERVAL_NANOS);
    }

    /** The same, for the {@code readRetry} field a class keeps. */
    public static void elapse(Class<?> type, Object owner) throws ReflectiveOperationException {
        Field retry = type.getDeclaredField("readRetry");
        retry.setAccessible(true);
        elapse((ReadRetry) retry.get(owner));
    }
}
