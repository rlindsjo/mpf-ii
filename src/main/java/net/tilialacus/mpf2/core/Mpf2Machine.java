package net.tilialacus.mpf2.core;

import java.util.function.IntConsumer;

/** The CPU wired to the MPF-II bus. */
public final class Mpf2Machine {

    public static final int CLOCK_HZ = 1_021_800;

    /** The ROM's keyboard scan, from its first instruction to just past its last. */
    private static final int SCAN_START = 0xF043;
    private static final int SCAN_END = 0xF0B6;
    /** The ROM's printer driver, which reads $C010 to see whether the printer is busy. */
    private static final int PRINTER_START = 0xC200;
    private static final int PRINTER_END = 0xC2D0;

    private final Mpf2Bus bus;
    private final Cpu6502 cpu;
    private final Typist typist;
    private final TapeTrap tapeTrap;
    private final Beam beam;
    private final boolean trapsTape;
    private Tape tape;
    /** A recording in place of a tape, or null. */
    private TapeDeck deck;
    private Speaker speaker;
    /** Cycles run since the machine was made. */
    private long clock;
    /** Cycles run beyond what was asked for, owed back on the next call. */
    private long overrun;

    public Mpf2Machine(SystemRom rom) {
        bus = new Mpf2Bus(rom);
        cpu = new Cpu6502(bus);
        typist = new Typist(bus.keyboard());
        tapeTrap = new TapeTrap(bus, cpu);
        beam = new Beam(bus);
        trapsTape = rom.isMpfIi();
        reset();
    }

    public Mpf2Bus bus() {
        return bus;
    }

    public Cpu6502 cpu() {
        return cpu;
    }

    public Typist typist() {
        return typist;
    }

    /** The picture as sent to the television. */
    public Beam screen() {
        return beam;
    }

    /**
     * Whether reading the speaker or a display switch returns the byte being
     * shown, which lets a program follow the beam. Off unless asked for: it has
     * not been confirmed on a real MPF-II.
     */
    public void setFloatingBus(boolean on) {
        bus.setFloating(on ? beam::fetching : () -> 0);
    }

    /** Has the speaker's sound collected, to be taken with {@link #sound}. */
    public void connectSpeaker(Speaker connected) {
        speaker = connected;
        connected.start(clock);
        bus.setSpeaker(() -> connected.flip(clock));
    }

    /** The speaker's samples since the last call; none without a speaker. */
    public short[] sound() {
        return speaker == null ? new short[0] : speaker.samples(clock);
    }

    /** Puts a printer on the port, to be given each byte sent to it. */
    public void connectPrinter(IntConsumer printer) {
        bus.setPrinter(printer);
    }

    /** PAL until told otherwise. The processor runs at the same speed with either. */
    public void setTvStandard(TvStandard standard) {
        beam.setStandard(standard);
    }

    /**
     * Makes SAVE and LOAD use the tape. Only the known ROM is intercepted; with
     * any other, or no tape, the ROM's own routines run.
     */
    public void insertTape(Tape inserted) {
        ejectTape();
        tapeTrap.reset();
        tape = inserted;
    }

    public void ejectTape() {
        tape = null;
        deck = null;
        bus.setTapeInput(() -> false);
        bus.setTapeOutput(() -> { });
    }

    /**
     * Puts in a sound recording of a tape, which the ROM decodes and records
     * itself, in the Apple II format.
     */
    public void insertRecording(TapeRecording recording) {
        ejectTape();
        TapeDeck inserted = new TapeDeck(recording);
        deck = inserted;
        bus.setTapeInput(inserted::signal);
        bus.setTapeOutput(inserted::flip);
    }

    public void rewindRecording() {
        if (deck != null) {
            deck.rewind();
        }
    }

    /** Whether the machine is reading or making a recording just now. */
    public boolean usingRecording() {
        return deck != null && deck.running();
    }

    /** The Reset key: clears the soft switches and restarts from the reset vector. */
    public void reset() {
        typist.clear();
        tapeTrap.reset();
        if (deck != null) {
            deck.stop();
        }
        bus.switches().reset();
        cpu.reset();
        overrun = 0;
    }

    /**
     * Switches off and on again: RAM is emptied and the ROM starts from scratch,
     * which helps where a program has left memory that Reset cannot recover
     * from. An inserted tape stays where it is.
     */
    public void powerCycle() {
        bus.clear();
        reset();
    }

    /** Runs whole instructions for, on average, the given number of cycles. */
    public void run(long cycles) {
        long done = overrun;
        while (done < cycles) {
            if (tape != null && trapsTape && !bus.switches().ramBank()) {
                tapeTrap.intercept(tape);
            }
            int at = cpu.pc();
            if (deck != null && !bus.switches().ramBank()) {
                deck.watch(cpu);
            }
            // The printer's busy line and the tape input share an address with the keys.
            bus.keyboard().setCounting((at < PRINTER_START || at >= PRINTER_END) && !usingRecording());
            int scans = bus.keyboard().scans();
            int step = cpu.step();
            if (scans != bus.keyboard().scans() && (at < SCAN_START || at >= SCAN_END)) {
                typist.polledByProgram();
            }
            if (deck != null) {
                deck.advance(cpu, step);
            }
            typist.tick(step);
            beam.advance(step);
            clock += step;
            done += step;
        }
        overrun = done - cycles;
    }
}
