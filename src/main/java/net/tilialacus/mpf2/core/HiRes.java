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
    /** The bytes of one whole picture. */
    public static final int VIDEO_BYTES = BYTES_PER_ROW * HEIGHT;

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
        decode(snapshot(bus), pixels);
    }

    /** The same from a picture's bytes, {@value #VIDEO_BYTES} of them, top line first. */
    public static void decode(byte[] video, boolean[] pixels) {
        for (int y = 0; y < HEIGHT; y++) {
            for (int column = 0; column < BYTES_PER_ROW; column++) {
                int bits = video[y * BYTES_PER_ROW + column];
                for (int bit = 0; bit < 7; bit++) {
                    pixels[y * WIDTH + column * 7 + bit] = (bits & (1 << bit)) != 0;
                }
            }
        }
    }

    /** Like {@link #decodeColour(byte[], HiResColour[])}, from the page being shown. */
    public static void decodeColour(Mpf2Bus bus, HiResColour[] pixels) {
        decodeColour(snapshot(bus), pixels);
    }

    /**
     * The picture as a colour screen shows it. A lit dot with a lit neighbour is
     * white. A lone one takes its colour from its column, even or odd, and from
     * bit 7 of its byte. Such dots two apart merge into a solid line of colour,
     * which is how areas are coloured.
     */
    public static void decodeColour(byte[] video, HiResColour[] pixels) {
        boolean[] lit = new boolean[WIDTH * HEIGHT];
        decode(video, lit);
        for (int y = 0; y < HEIGHT; y++) {
            int start = y * WIDTH;
            for (int x = 0; x < WIDTH; x++) {
                if (!lit[start + x]) {
                    pixels[start + x] = HiResColour.BLACK;
                } else if (x > 0 && lit[start + x - 1] || x < WIDTH - 1 && lit[start + x + 1]) {
                    pixels[start + x] = HiResColour.WHITE;
                } else {
                    boolean high = (video[y * BYTES_PER_ROW + x / 7] & 0x80) != 0;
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

    /**
     * Gives colour only half the sharpness of the dots, roughly as a television
     * does: a coloured dot also covers the black other dot of its pair (columns
     * 0 and 1, 2 and 3, and so on). Areas of different colours then line up.
     */
    public static void softenColour(HiResColour[] pixels) {
        for (int even = 0; even < pixels.length; even += 2) {
            HiResColour left = pixels[even];
            HiResColour right = pixels[even + 1];
            if (right == HiResColour.BLACK && left != HiResColour.WHITE) {
                pixels[even + 1] = left;
            } else if (left == HiResColour.BLACK && right != HiResColour.WHITE) {
                pixels[even] = right;
            }
        }
    }

    /** Copies screen line {@code y} of the page being shown into a picture. */
    static void copyLine(Mpf2Bus bus, int y, byte[] video) {
        int row = rowAddress(bus.switches().pageTwo() ? PAGE_TWO : PAGE_ONE, y);
        for (int column = 0; column < BYTES_PER_ROW; column++) {
            video[y * BYTES_PER_ROW + column] = (byte) bus.read(row + column);
        }
    }

    private static byte[] snapshot(Mpf2Bus bus) {
        byte[] video = new byte[VIDEO_BYTES];
        for (int y = 0; y < HEIGHT; y++) {
            copyLine(bus, y, video);
        }
        return video;
    }
}
