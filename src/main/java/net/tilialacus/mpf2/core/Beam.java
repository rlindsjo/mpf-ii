package net.tilialacus.mpf2.core;

/**
 * What a television has been sent. It reads the screen memory a line at a time
 * as the machine runs, 50 or 60 times a second, so a program that changes the screen
 * in the middle of a picture shows on it as it would have done.
 */
public final class Beam {

    static final int CYCLES_PER_LINE = 65;
    /** Cycles of a line before the first of its 40 visible bytes. */
    static final int BLANK_CYCLES = 25;
    private int lines = TvStandard.PAL.lines;

    private final Mpf2Bus bus;
    private final byte[] video = new byte[HiRes.VIDEO_BYTES];
    private int line;
    private int cycles;

    Beam(Mpf2Bus bus) {
        this.bus = bus;
    }

    /** Moves on by the cycles the processor has used. */
    void advance(int elapsed) {
        cycles += elapsed;
        while (cycles >= CYCLES_PER_LINE) {
            cycles -= CYCLES_PER_LINE;
            if (line < HiRes.HEIGHT) {
                HiRes.copyLine(bus, line, video);
            }
            line = (line + 1) % lines;
        }
    }

    void setStandard(TvStandard standard) {
        lines = standard.lines;
    }

    /**
     * The byte the video circuit is reading from screen memory just now, or 0
     * while the beam is outside the picture. Real hardware reads other memory
     * then, which is not modelled.
     */
    int fetching() {
        if (line >= HiRes.HEIGHT || cycles < BLANK_CYCLES) {
            return 0;
        }
        int page = bus.switches().pageTwo() ? 0xA000 : 0x2000;
        return bus.read(HiRes.rowAddress(page, line) + cycles - BLANK_CYCLES);
    }

    /** The last picture line by line, 40 bytes each; updated as the machine runs. */
    public byte[] video() {
        return video;
    }

    public Mpf2Bus bus() {
        return bus;
    }
}
