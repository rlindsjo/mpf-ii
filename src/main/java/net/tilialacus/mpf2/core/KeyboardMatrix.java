package net.tilialacus.mpf2.core;

import java.util.EnumSet;
import java.util.Set;

/** Which keys are held down, and what the matrix scan reads back. */
public final class KeyboardMatrix {

    private static final int CTRL_ROW = 8;

    private final Set<Key> pressed = EnumSet.noneOf(Key.class);

    private int keyReads;
    private int emptyReads;
    private int scans;
    private boolean counting = true;

    public void press(Key key) {
        pressed.add(key);
    }

    public void release(Key key) {
        pressed.remove(key);
    }

    public void releaseAll() {
        pressed.clear();
    }

    /** Scans since {@link #forgetReads} that returned a key other than a modifier. */
    int keyReads() {
        return keyReads;
    }

    /** Scans of row 0, so about one per pass, that returned nothing since {@link #forgetReads}. */
    int emptyReads() {
        return emptyReads;
    }

    /** Every scan ever made, to notice that one happened. */
    int scans() {
        return scans;
    }

    /** Off while $C010 is read for something other than the keys. */
    void setCounting(boolean on) {
        counting = on;
    }

    void forgetReads() {
        keyReads = 0;
        emptyReads = 0;
    }

    /**
     * @param rowMask     one bit for each of the rows 0-7 to scan
     * @param includeCtrl whether the Ctrl line is gated onto the columns
     */
    int scan(int rowMask, boolean includeCtrl) {
        int columns = 0;
        boolean typed = false;
        for (Key key : pressed) {
            boolean selected = key.row == CTRL_ROW ? includeCtrl : (rowMask & (1 << key.row)) != 0;
            if (selected) {
                columns |= 1 << key.column;
                typed |= key != Key.SHIFT && key != Key.CONTROL;
            }
        }
        if (!counting) {
            return columns;
        }
        scans++;
        if (typed) {
            keyReads++;
        } else if (columns == 0 && (rowMask & 1) != 0) {
            emptyReads++;
        }
        return columns;
    }
}
