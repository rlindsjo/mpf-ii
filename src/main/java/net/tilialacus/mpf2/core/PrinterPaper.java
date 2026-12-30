package net.tilialacus.mpf2.core;

import java.util.ArrayList;
import java.util.List;

/**
 * What a printer on the port makes of the bytes it is sent.
 *
 * <p>The ROM prints only dots, for {@code PRTON} as for {@code HC}: {@code $01}
 * to start, then for each dot line {@code $05} and 40 bytes as in screen memory.
 * The dots are kept, and each 8 lines are also read back as a line of text by
 * comparing them with the ROM's font. Any other byte is taken to be a character,
 * which is our own choice: the ROM sends none.
 */
public final class PrinterPaper {

    /** Bytes in a dot line, 7 dots in each. */
    public static final int LINE_BYTES = 40;

    private static final int DOT_LINE = 0x05;
    private static final int FONT = 0xF200;
    private static final int GLYPHS = 64;
    private static final int GLYPH_LINES = 8;

    private final int[][] font = new int[GLYPHS][GLYPH_LINES];
    private final StringBuilder text = new StringBuilder();
    private final List<byte[]> dotLines = new ArrayList<>();
    private final List<byte[]> textRow = new ArrayList<>();
    private byte[] line;
    private int filled;

    public PrinterPaper(SystemRom rom) {
        for (int glyph = 0; glyph < GLYPHS; glyph++) {
            for (int y = 0; y < GLYPH_LINES; y++) {
                font[glyph][y] = rom.read(FONT + glyph * GLYPH_LINES + y) & 0x7F;
            }
        }
    }

    /** One byte from the port. */
    public void accept(int value) {
        if (line != null) {
            line[filled++] = (byte) (value & 0x7F);
            if (filled == LINE_BYTES) {
                print(line);
                line = null;
            }
        } else if (value == DOT_LINE) {
            line = new byte[LINE_BYTES];
            filled = 0;
        } else {
            character(value & 0x7F);
        }
    }

    /** Gives up on a dot line only partly sent, as when the computer is reset. */
    public void abandonLine() {
        line = null;
        textRow.clear();
    }

    /** Whether there is anything not yet taken. */
    public boolean hasOutput() {
        return !text.isEmpty() || !dotLines.isEmpty();
    }

    /** The text printed since the last call. */
    public String takeText() {
        String taken = text.toString();
        text.setLength(0);
        return taken;
    }

    /** The dot lines printed since the last call, top first. */
    public List<byte[]> takeDotLines() {
        List<byte[]> taken = List.copyOf(dotLines);
        dotLines.clear();
        return taken;
    }

    private void character(int code) {
        if (code == '\r') {
            text.append('\n');
        } else if (code >= ' ') {
            text.append((char) code);
        }
    }

    private void print(byte[] dots) {
        dotLines.add(dots);
        textRow.add(dots);
        if (textRow.size() == GLYPH_LINES) {
            StringBuilder row = new StringBuilder();
            for (int column = 0; column < LINE_BYTES; column++) {
                row.append(read(column));
            }
            text.append(row.toString().stripTrailing()).append('\n');
            textRow.clear();
        }
    }

    /** The character in a column of the text row, normal or inverse, or {@code ?}. */
    private char read(int column) {
        for (int flip : new int[] {0, 0x7F}) {
            for (int glyph = 0; glyph < GLYPHS; glyph++) {
                if (matches(column, font[glyph], flip)) {
                    // The font starts at @, and space follows _.
                    return (char) (glyph < 32 ? glyph + 64 : glyph);
                }
            }
        }
        return '?';
    }

    private boolean matches(int column, int[] glyph, int flip) {
        for (int y = 0; y < GLYPH_LINES; y++) {
            if (textRow.get(y)[column] != (glyph[y] ^ flip)) {
                return false;
            }
        }
        return true;
    }
}
