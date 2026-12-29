package net.tilialacus.mpf2.core;

/**
 * Converts elapsed host time into CPU cycles, so emulated speed does not depend
 * on how precise the host timer is.
 */
public final class ClockPacer {

    /** Longer gaps (a sleeping laptop, a debugger) are not caught up on. */
    static final long MAX_GAP_NANOS = 100_000_000L;

    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private long previousNanos;
    private long remainder;

    public ClockPacer(long startNanos) {
        previousNanos = startNanos;
    }

    /** Cycles to run to catch up with {@code nowNanos}. */
    public long cyclesUntil(long nowNanos) {
        long elapsed = Math.min(nowNanos - previousNanos, MAX_GAP_NANOS);
        previousNanos = nowNanos;
        long scaled = elapsed * Mpf2Machine.CLOCK_HZ + remainder;
        remainder = scaled % NANOS_PER_SECOND;
        return scaled / NANOS_PER_SECOND;
    }
}
