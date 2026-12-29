package net.tilialacus.mpf2.core;

/** The CPU wired to the MPF-II bus. */
public final class Mpf2Machine {

    public static final int CLOCK_HZ = 1_021_800;

    private final Mpf2Bus bus;
    private final Cpu6502 cpu;
    private final Typist typist;
    /** Cycles run beyond what was asked for, owed back on the next call. */
    private long overrun;

    public Mpf2Machine(SystemRom rom) {
        bus = new Mpf2Bus(rom);
        cpu = new Cpu6502(bus);
        typist = new Typist(bus.keyboard());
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

    /** The Reset key: clears the soft switches and restarts from the reset vector. */
    public void reset() {
        typist.clear();
        bus.switches().reset();
        cpu.reset();
        overrun = 0;
    }

    /** Runs whole instructions for, on average, the given number of cycles. */
    public void run(long cycles) {
        long done = overrun;
        while (done < cycles) {
            int step = cpu.step();
            typist.tick(step);
            done += step;
        }
        overrun = done - cycles;
    }
}
