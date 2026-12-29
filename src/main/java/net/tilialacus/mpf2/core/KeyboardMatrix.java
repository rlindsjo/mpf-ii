package net.tilialacus.mpf2.core;

import java.util.EnumSet;
import java.util.Set;

/** Which keys are held down, and what the matrix scan reads back. */
public final class KeyboardMatrix {

    private static final int CTRL_ROW = 8;

    private final Set<Key> pressed = EnumSet.noneOf(Key.class);

    public void press(Key key) {
        pressed.add(key);
    }

    public void release(Key key) {
        pressed.remove(key);
    }

    public void releaseAll() {
        pressed.clear();
    }

    /**
     * @param rowMask     one bit for each of the rows 0-7 to scan
     * @param includeCtrl whether the Ctrl line is gated onto the columns
     */
    int scan(int rowMask, boolean includeCtrl) {
        int columns = 0;
        for (Key key : pressed) {
            boolean selected = key.row == CTRL_ROW ? includeCtrl : (rowMask & (1 << key.row)) != 0;
            if (selected) {
                columns |= 1 << key.column;
            }
        }
        return columns;
    }
}
