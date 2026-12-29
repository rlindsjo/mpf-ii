package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;

import org.junit.jupiter.api.Test;

class TypistTest {

    private static final int A_DOWN = 0x20; // row 1, column 5
    private static final int B_DOWN = 0x02; // row 0, column 1

    private final KeyboardMatrix matrix = new KeyboardMatrix();
    private final Typist typist = new Typist(matrix);

    /** What is on the matrix, without counting as a read by the machine. */
    private int down() {
        int columns = matrix.scan(0xFF, false);
        matrix.forgetReads();
        return columns;
    }

    /** The machine scans the whole matrix, row by row. */
    private void machineScans(int passes) {
        for (int pass = 0; pass < passes; pass++) {
            for (int row = 0; row < 8; row++) {
                matrix.scan(1 << row, false);
            }
        }
    }

    private void tap(int source, Key key) {
        typist.press(source, Set.of(key));
        typist.release(source);
    }

    /** Lets the held stroke be read for long enough. */
    private void readKey() {
        typist.tick(Typist.MIN_HOLD);
        machineScans(Typist.KEY_READS);
        typist.tick(1);
    }

    /** Lets the empty matrix be seen for long enough. */
    private void readGap() {
        typist.tick(Typist.MIN_GAP);
        machineScans(Typist.EMPTY_READS);
        typist.tick(1);
    }

    @Test
    void theFirstStrokeGoesDownAtOnce() {
        tap(1, Key.A);
        typist.tick(1);

        assertEquals(A_DOWN, down());
    }

    @Test
    void aKeyStaysDownUntilTheMachineHasReadIt() {
        tap(1, Key.A);
        typist.tick(1);
        typist.tick(Typist.PATIENCE / 2);

        machineScans(Typist.KEY_READS - 1);
        typist.tick(1);
        assertEquals(A_DOWN, matrix.scan(0x02, false)); // the last read needed
        typist.tick(1);
        assertEquals(0, down());
    }

    @Test
    void occasionalGlancesDoNotCountAsReadingTheKey() {
        tap(1, Key.A);
        typist.tick(1);

        for (int glance = 0; glance < 2 * Typist.KEY_READS; glance++) {
            machineScans(1);
            typist.tick(1);
            typist.tick(Typist.QUIET);
        }

        assertEquals(A_DOWN, down());
    }

    @Test
    void pastedKeysWaitLongerForTheMachine() {
        typist.type(Set.of(Key.A));
        typist.tick(1);

        typist.tick(Typist.PATIENCE);
        assertEquals(A_DOWN, down());
        typist.tick(Typist.PASTE_PATIENCE);
        assertEquals(0, down());
    }

    @Test
    void anUnreadKeyIsEventuallyGivenUp() {
        tap(1, Key.A);
        typist.tick(1);

        typist.tick(Typist.PATIENCE);

        assertEquals(0, down());
    }

    @Test
    void aKeyStaysDownWhileTheHostKeyDoes() {
        typist.press(1, Set.of(Key.A));
        typist.tick(1);

        readKey();
        assertEquals(A_DOWN, down());
        typist.release(1);
        readKey();
        assertEquals(0, down());
    }

    @Test
    void theNextStrokeWaitsUntilTheGapHasBeenSeen() {
        tap(1, Key.A);
        tap(1, Key.A);
        typist.tick(1);
        readKey();

        typist.tick(Typist.PATIENCE / 2);
        assertEquals(0, down());
        readGap();
        assertEquals(A_DOWN, down());
    }

    @Test
    void aNewKeyTakesOverFromOneStillHeld() {
        typist.press(1, Set.of(Key.A));
        typist.press(2, Set.of(Key.B));
        typist.tick(1);

        readKey();
        readGap();

        assertEquals(B_DOWN, down());
    }

    @Test
    void hostAutoRepeatDoesNotRetype() {
        typist.press(1, Set.of(Key.A));
        typist.tick(1);
        typist.press(1, Set.of(Key.A));
        typist.release(1);

        readKey();
        readGap();

        assertEquals(0, down());
    }

    @Test
    void queuedStrokesPlayInOrderAndLetGo() {
        typist.type(Set.of(Key.A));
        typist.type(Set.of(Key.B));
        typist.tick(1);
        assertEquals(A_DOWN, down());

        readKey();
        readGap();
        assertEquals(B_DOWN, down());
        readKey();
        assertEquals(0, down());
    }

    @Test
    void knowsWhenPastedStrokesRemain() {
        typist.press(1, Set.of(Key.A));
        assertFalse(typist.pasting());

        typist.type(Set.of(Key.B));
        assertTrue(typist.pasting());
        readKey(); // the host's key
        typist.release(1);
        readKey();
        readGap(); // the last pasted stroke goes down
        assertFalse(typist.pasting());
    }

    @Test
    void aProgramThatPollsSeesKeysComeUpAtOnce() {
        typist.press(1, Set.of(Key.A));
        typist.tick(1);
        typist.polledByProgram();
        typist.release(1);

        typist.tick(Typist.MIN_HOLD);

        assertEquals(0, down());
    }

    @Test
    void clearDropsHeldAndWaitingKeys() {
        typist.press(1, Set.of(Key.A));
        typist.tick(1);
        typist.press(2, Set.of(Key.A));

        typist.clear();
        typist.tick(Typist.PATIENCE);

        assertEquals(0, down());
    }
}
