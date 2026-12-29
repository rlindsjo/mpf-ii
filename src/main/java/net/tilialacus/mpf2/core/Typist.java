package net.tilialacus.mpf2.core;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Set;

/**
 * Plays keystrokes into the matrix one at a time, in emulated time.
 *
 * <p>To read a key the ROM first waits until several scans in a row find nothing,
 * then until several find a key, and it does not scan at all while busy with a
 * line. So each stroke is held, and followed by a gap, until the matrix has been
 * read often enough, however briefly the host key was tapped. A held stroke then
 * stays down as long as the host key does and nothing else is waiting.
 */
public final class Typist {

    static final int MIN_HOLD = Mpf2Machine.CLOCK_HZ / 50; // 20 ms
    static final int MIN_GAP = Mpf2Machine.CLOCK_HZ / 50;
    /** When to give up on a program that does not read the keyboard. */
    static final int PATIENCE = Mpf2Machine.CLOCK_HZ; // 1 s
    /*
     * The ROM also glances at the keyboard for Ctrl-C and Ctrl-S, so these are
     * well above the few reads that causes.
     */
    static final int KEY_READS = 12;
    static final int EMPTY_READS = 8;

    private static final class Stroke {
        private final int source;
        private final Set<Key> keys;
        private boolean lifted;

        private Stroke(int source, Set<Key> keys) {
            this.source = source;
            this.keys = keys;
        }
    }

    private final KeyboardMatrix matrix;
    private final Deque<Stroke> waiting = new ArrayDeque<>();
    private Stroke held;
    /** Cycles since the last stroke went down or came up. */
    private int elapsed = PATIENCE;

    Typist(KeyboardMatrix matrix) {
        this.matrix = matrix;
    }

    /**
     * A host key went down. Repeats from the same source are ignored until it
     * has been released.
     */
    public void press(int source, Set<Key> keys) {
        if (isDown(held, source) || waiting.stream().anyMatch(s -> isDown(s, source))) {
            return;
        }
        waiting.add(new Stroke(source, Set.copyOf(keys)));
    }

    /** A host key came up. */
    public void release(int source) {
        if (isDown(held, source)) {
            held.lifted = true;
        }
        waiting.stream().filter(s -> isDown(s, source)).forEach(s -> s.lifted = true);
    }

    public void releaseAll() {
        if (held != null) {
            held.lifted = true;
        }
        waiting.forEach(s -> s.lifted = true);
    }

    /** Drops everything, including strokes not yet played. */
    void clear() {
        waiting.clear();
        held = null;
        elapsed = PATIENCE;
        matrix.releaseAll();
    }

    /** Advances by a number of CPU cycles. */
    void tick(int cycles) {
        elapsed = Math.min(elapsed + cycles, PATIENCE);
        if (held != null) {
            if ((held.lifted || !waiting.isEmpty())
                    && registered(matrix.keyReads(), KEY_READS, MIN_HOLD)) {
                held.keys.forEach(matrix::release);
                held = null;
                restartClock();
            }
        } else if (!waiting.isEmpty() && registered(matrix.emptyReads(), EMPTY_READS, MIN_GAP)) {
            held = waiting.remove();
            held.keys.forEach(matrix::press);
            restartClock();
        }
    }

    private boolean registered(int reads, int enough, int minimumCycles) {
        return elapsed >= PATIENCE || (reads >= enough && elapsed >= minimumCycles);
    }

    private void restartClock() {
        elapsed = 0;
        matrix.forgetReads();
    }

    private static boolean isDown(Stroke stroke, int source) {
        return stroke != null && stroke.source == source && !stroke.lifted;
    }
}
