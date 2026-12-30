package net.tilialacus.mpf2.core;

import java.util.Arrays;

/**
 * A recorder on the tape input and output. It runs only while one of the ROM's
 * read or write routines does, as if someone pressed the keys at the right
 * moments.
 */
final class TapeDeck {

    private enum Mode { STOPPED, PLAYING, RECORDING }

    private final TapeRecording recording;
    private Mode mode = Mode.STOPPED;
    /** How far the playback has come; recording does not move it. */
    private long position;
    /** Cycles since the recording began, and when the output changed. */
    private long recorded;
    private long[] flips = new long[1024];
    private int count;
    /** The stack as the routine began; it is above this once it returns. */
    private int stack;

    TapeDeck(TapeRecording recording) {
        this.recording = recording;
    }

    /** Before an instruction: starts the tape if a read or write begins here. */
    void watch(Cpu6502 cpu) {
        if (mode != Mode.STOPPED) {
            return;
        }
        if (cpu.pc() == TapeTrap.READ_ENTRY || cpu.pc() == TapeTrap.SHAPE_READ) {
            mode = Mode.PLAYING;
        } else if (cpu.pc() == TapeTrap.WRITE_ENTRY) {
            mode = Mode.RECORDING;
            recorded = 0;
            count = 0;
        }
        stack = cpu.sp();
    }

    /** After an instruction: moves the tape, and stops it when the routine is over. */
    void advance(Cpu6502 cpu, int cycles) {
        if (mode == Mode.STOPPED) {
            return;
        }
        if (mode == Mode.PLAYING) {
            position += cycles;
        } else {
            recorded += cycles;
        }
        if (cpu.sp() > stack) {
            if (mode == Mode.RECORDING) {
                recording.record(flips, count);
            }
            mode = Mode.STOPPED;
        }
    }

    /** The program changed the tape output. */
    void flip() {
        if (mode == Mode.RECORDING) {
            if (count == flips.length) {
                flips = Arrays.copyOf(flips, count * 2);
            }
            flips[count++] = recorded;
        }
    }

    boolean running() {
        return mode != Mode.STOPPED;
    }

    boolean signal() {
        return recording.high(position);
    }

    /** As on Reset: what was being recorded is lost. */
    void stop() {
        mode = Mode.STOPPED;
    }

    void rewind() {
        position = 0;
    }
}
