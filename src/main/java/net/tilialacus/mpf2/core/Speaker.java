package net.tilialacus.mpf2.core;

import java.util.Arrays;

/**
 * The speaker: one bit that programs flip, turned into audio samples. A sample
 * is the average of the bit over its time, so that flips between two samples are
 * not lost, and a filter lets a bit left high fade to silence.
 */
public final class Speaker {

    private static final double VOLUME = 0.25;
    /** How much of a steady level is left after one sample. */
    private static final double FADE = 0.995;

    private final double cyclesPerSample;
    private long[] flips = new long[1024];
    private int count;
    private boolean high;
    /** Where the next sample begins, in cycles. */
    private double from;
    private double previous;
    private double filtered;

    public Speaker(int sampleRate) {
        cyclesPerSample = (double) Mpf2Machine.CLOCK_HZ / sampleRate;
    }

    /** Starts listening at this cycle, forgetting what came before. */
    void start(long cycle) {
        from = cycle;
        count = 0;
    }

    void flip(long cycle) {
        if (count == flips.length) {
            flips = Arrays.copyOf(flips, count * 2);
        }
        flips[count++] = cycle;
    }

    /** The samples for the time up to this cycle that have not been taken yet. */
    short[] samples(long now) {
        short[] samples = new short[(int) Math.max(0, (now - from) / cyclesPerSample)];
        int next = 0;
        for (int i = 0; i < samples.length; i++) {
            double to = from + cyclesPerSample;
            double at = from;
            double up = 0;
            while (next < count && flips[next] < to) {
                double flip = Math.max(at, flips[next++]);
                up += high ? flip - at : 0;
                at = flip;
                high = !high;
            }
            up += high ? to - at : 0;
            from = to;

            double level = up / cyclesPerSample;
            filtered = FADE * filtered + level - previous;
            previous = level;
            samples[i] = (short) (Math.max(-1, Math.min(1, filtered)) * VOLUME * Short.MAX_VALUE);
        }
        count -= next;
        System.arraycopy(flips, next, flips, 0, count);
        return samples;
    }
}
