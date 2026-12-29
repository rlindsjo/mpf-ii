package net.tilialacus.mpf2.core;

/**
 * What a television has been sent. It reads the screen memory a line at a time
 * as the machine runs, 50 times a second as in Europe, so a program that changes the screen
 * in the middle of a picture shows on it as it would have done.
 */
public final class Beam {

    static final int CYCLES_PER_LINE = 65;
    /** Including the lines below the picture, while the beam returns to the top. */
    static final int LINES = 312;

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
            line = (line + 1) % LINES;
        }
    }

    /** The last picture line by line, 40 bytes each; updated as the machine runs. */
    public byte[] video() {
        return video;
    }

    public Mpf2Bus bus() {
        return bus;
    }
}
