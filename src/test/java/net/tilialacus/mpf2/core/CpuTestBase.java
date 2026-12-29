package net.tilialacus.mpf2.core;

/** A CPU on 64 KB of flat RAM, with programs placed at $0200. */
abstract class CpuTestBase {

    static final int ORIGIN = 0x0200;

    final FlatMemory memory = new FlatMemory();
    final Cpu6502 cpu = new Cpu6502(memory);

    /** Loads a program at the origin and resets the CPU into it. */
    void program(int... bytes) {
        poke(ORIGIN, bytes);
        poke(0xFFFC, ORIGIN & 0xFF, ORIGIN >> 8);
        cpu.reset();
    }

    void poke(int address, int... bytes) {
        for (int i = 0; i < bytes.length; i++) {
            memory.write(address + i, bytes[i]);
        }
    }

    /** Runs a number of instructions and returns the cycles they took. */
    int run(int instructions) {
        int cycles = 0;
        for (int i = 0; i < instructions; i++) {
            cycles += cpu.step();
        }
        return cycles;
    }

    boolean flag(char name) {
        return (cpu.status() & (1 << "CZIDB-VN".indexOf(name))) != 0;
    }
}
