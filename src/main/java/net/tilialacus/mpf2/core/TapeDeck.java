package net.tilialacus.mpf2.core;

/**
 * Plays a recording into the tape input. It moves only while one of the ROM's
 * read routines runs, as if someone pressed play and pause at the right moments.
 */
final class TapeDeck {

    private final TapeRecording recording;
    private long position;
    private boolean playing;
    /** The stack as the read began; it is above this once the routine returns. */
    private int stack;

    TapeDeck(TapeRecording recording) {
        this.recording = recording;
    }

    /** Before an instruction: starts the tape if a read begins here. */
    void watch(Cpu6502 cpu) {
        if (!playing && (cpu.pc() == TapeTrap.READ_ENTRY || cpu.pc() == TapeTrap.SHAPE_READ)) {
            playing = true;
            stack = cpu.sp();
        }
    }

    /** After an instruction: moves the tape, and stops it when the read is over. */
    void advance(Cpu6502 cpu, int cycles) {
        if (playing) {
            position += cycles;
            playing = cpu.sp() <= stack;
        }
    }

    boolean playing() {
        return playing;
    }

    boolean signal() {
        return recording.high(position);
    }

    void stop() {
        playing = false;
    }

    void rewind() {
        position = 0;
    }
}
