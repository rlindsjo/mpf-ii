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
public final class Typist implements Keystrokes {

    static final int MIN_HOLD = Mpf2Machine.CLOCK_HZ / 50; // 20 ms
    static final int MIN_GAP = Mpf2Machine.CLOCK_HZ / 50;
    /** When to give up on a program that does not read the keyboard. */
    static final int PATIENCE = Mpf2Machine.CLOCK_HZ; // 1 s
    /** Longer for pasted text, which may follow a command with much output. */
    static final int PASTE_PATIENCE = 60 * Mpf2Machine.CLOCK_HZ;
    /** Reads further apart than this are passing glances, and do not add up. */
    static final int QUIET = 3000;
    /*
     * The ROM also glances at the keyboard for Ctrl-C and Ctrl-S, so these are
     * well above the few reads that causes.
     */
    static final int KEY_READS = 12;
    static final int EMPTY_READS = 8;

    private static final int NO_SOURCE = -1;

    private static final class Stroke {
        private final int source;
        private final Set<Key> keys;
        private final int patience;
        private boolean lifted;

        private Stroke(int source, Set<Key> keys, int patience) {
            this.source = source;
            this.keys = keys;
            this.patience = patience;
        }
    }

    private final KeyboardMatrix matrix;
    private final Deque<Stroke> waiting = new ArrayDeque<>();
    private Stroke held;
    /** Cycles since the last stroke went down or came up. */
    private int elapsed = PASTE_PATIENCE;
    private int sinceRead;
    private int sincePolled = PATIENCE;
    private int readsSeen;

    Typist(KeyboardMatrix matrix) {
        this.matrix = matrix;
    }

    /**
     * Whether pasted strokes are still waiting their turn. The last one does not
     * count once it is down: it may stay there for as long as a program it
     * started keeps running.
     */
    public boolean pasting() {
        return waiting.stream().anyMatch(s -> s.source == NO_SOURCE);
    }

    /** Whether any stroke is still to be played or let go. */
    public boolean busy() {
        return held != null || !waiting.isEmpty();
    }

    /** Queues a stroke that no host key holds, as when pasting. */
    public void type(Set<Key> keys) {
        Stroke stroke = new Stroke(NO_SOURCE, Set.copyOf(keys), PASTE_PATIENCE);
        stroke.lifted = true;
        waiting.add(stroke);
    }

    /** Repeats from a source are ignored until it has been released. */
    @Override
    public void press(int source, Set<Key> keys) {
        if (isDown(held, source) || waiting.stream().anyMatch(s -> isDown(s, source))) {
            return;
        }
        waiting.add(new Stroke(source, Set.copyOf(keys), PATIENCE));
    }

    @Override
    public void release(int source) {
        if (isDown(held, source)) {
            held.lifted = true;
        }
        waiting.stream().filter(s -> isDown(s, source)).forEach(s -> s.lifted = true);
    }

    @Override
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
        elapsed = PASTE_PATIENCE;
        sincePolled = PATIENCE;
        matrix.releaseAll();
    }

    /**
     * A program read the matrix itself, not through the ROM's keyboard routine.
     * Games do that, and want to see keys go down and up when they really do.
     */
    void polledByProgram() {
        sincePolled = 0;
    }

    /** Advances by a number of CPU cycles. */
    void tick(int cycles) {
        elapsed = Math.min(elapsed + cycles, PASTE_PATIENCE);
        sincePolled = Math.min(sincePolled + cycles, PATIENCE);
        dropGlances(cycles);
        if (held != null) {
            if ((held.lifted || !waiting.isEmpty())
                    && registered(matrix.keyReads(), KEY_READS, MIN_HOLD, held.patience)) {
                held.keys.forEach(matrix::release);
                held = null;
                restartClock();
            }
        } else if (!waiting.isEmpty()
                && registered(matrix.emptyReads(), EMPTY_READS, MIN_GAP, waiting.peek().patience)) {
            held = waiting.remove();
            held.keys.forEach(matrix::press);
            restartClock();
        }
    }

    /** Forgets the reads counted so far if no more follow soon. */
    private void dropGlances(int cycles) {
        int reads = matrix.keyReads() + matrix.emptyReads();
        sinceRead = reads == readsSeen ? Math.min(sinceRead + cycles, QUIET) : 0;
        if (sinceRead >= QUIET) {
            matrix.forgetReads();
            reads = 0;
        }
        readsSeen = reads;
    }

    private boolean registered(int reads, int enough, int minimumCycles, int patience) {
        boolean read = reads >= enough || sincePolled < PATIENCE;
        return elapsed >= patience || (read && elapsed >= minimumCycles);
    }

    private void restartClock() {
        elapsed = 0;
        sinceRead = 0;
        readsSeen = 0;
        matrix.forgetReads();
    }

    private static boolean isDown(Stroke stroke, int source) {
        return stroke != null && stroke.source == source && !stroke.lifted;
    }
}
