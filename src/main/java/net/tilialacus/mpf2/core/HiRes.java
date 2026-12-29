package net.tilialacus.mpf2.core;

/**
 * Decodes the 280x192 high resolution bitmap. Rows are interleaved in memory as
 * on the Apple II; each byte holds seven pixels, leftmost in bit 0. Bit 7 only
 * affects colour.
 */
public final class HiRes {

    public static final int WIDTH = 280;
    public static final int HEIGHT = 192;

    private static final int PAGE_ONE = 0x2000;
    private static final int PAGE_TWO = 0xA000;
    private static final int BYTES_PER_ROW = 40;

    private HiRes() {
    }

    /** Address of the first byte of screen row {@code y} within a page. */
    public static int rowAddress(int pageBase, int y) {
        return pageBase
                + (y & 7) * 0x400
                + ((y >> 3) & 7) * 0x80
                + (y >> 6) * BYTES_PER_ROW;
    }

    /**
     * Fills {@code pixels} (row major, {@code WIDTH * HEIGHT}) from the page
     * currently selected by the soft switches.
     */
    public static void decode(Mpf2Bus bus, boolean[] pixels) {
        int page = bus.switches().pageTwo() ? PAGE_TWO : PAGE_ONE;
        for (int y = 0; y < HEIGHT; y++) {
            int row = rowAddress(page, y);
            for (int column = 0; column < BYTES_PER_ROW; column++) {
                int bits = bus.read(row + column);
                for (int bit = 0; bit < 7; bit++) {
                    pixels[y * WIDTH + column * 7 + bit] = (bits & (1 << bit)) != 0;
                }
            }
        }
    }

    /**
     * Like {@link #decode}, as a colour screen shows it. A lit dot with a lit
     * neighbour is white. A lone one takes its colour from its column, even or
     * odd, and from bit 7 of its byte. Such dots two apart merge into a solid
     * line of colour, which is how areas are coloured.
     */
    public static void decodeColour(Mpf2Bus bus, HiResColour[] pixels) {
        boolean[] lit = new boolean[WIDTH * HEIGHT];
        decode(bus, lit);
        int page = bus.switches().pageTwo() ? PAGE_TWO : PAGE_ONE;
        for (int y = 0; y < HEIGHT; y++) {
            int row = rowAddress(page, y);
            int start = y * WIDTH;
            for (int x = 0; x < WIDTH; x++) {
                if (!lit[start + x]) {
                    pixels[start + x] = HiResColour.BLACK;
                } else if (x > 0 && lit[start + x - 1] || x < WIDTH - 1 && lit[start + x + 1]) {
                    pixels[start + x] = HiResColour.WHITE;
                } else {
                    boolean high = (bus.read(row + x / 7) & 0x80) != 0;
                    boolean even = x % 2 == 0;
                    pixels[start + x] = high
                            ? even ? HiResColour.BLUE : HiResColour.ORANGE
                            : even ? HiResColour.PURPLE : HiResColour.GREEN;
                }
            }
            for (int x = 1; x < WIDTH - 1; x++) {
                HiResColour left = pixels[start + x - 1];
                if (!lit[start + x] && lit[start + x - 1] && lit[start + x + 1]
                        && left != HiResColour.WHITE && pixels[start + x + 1] != HiResColour.WHITE) {
                    pixels[start + x] = left;
                }
            }
        }
    }
}
