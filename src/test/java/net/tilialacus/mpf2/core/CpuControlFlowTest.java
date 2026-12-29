package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CpuControlFlowTest extends CpuTestBase {

    @Test
    void branchCyclesDependOnOutcomeAndPage() {
        program(0x18, 0xB0, 0x10, 0x90, 0x00, 0x90, 0x80);
        run(1);

        assertEquals(2, run(1));
        assertEquals(3, run(1));
        assertEquals(4, run(1));
        assertEquals(0x0187, cpu.pc());
    }

    @Test
    void returnFromSubroutineContinuesAfterTheCall() {
        program(0x20, 0x00, 0x03);
        poke(0x0300, 0x60);

        assertEquals(12, run(2));
        assertEquals(0x0203, cpu.pc());
    }

    @Test
    void indirectJumpWrapsWithinThePointersPage() {
        program(0x6C, 0xFF, 0x12);
        poke(0x12FF, 0x34);
        poke(0x1200, 0x56);
        poke(0x1300, 0x78);

        run(1);

        assertEquals(0x5634, cpu.pc());
    }

    @Test
    void brkAndRtiRoundTrip() {
        program(0x58, 0x00, 0xFF, 0xEA);
        poke(0xFFFE, 0x00, 0x03);
        poke(0x0300, 0x40);

        run(2);
        assertEquals(0x0300, cpu.pc());
        assertEquals(true, flag('I'));
        run(1);
        assertEquals(0x0203, cpu.pc());
        assertEquals(false, flag('I'));
    }

    @Test
    void irqIsMaskedUntilInterruptsAreEnabled() {
        program(0x58);
        poke(0xFFFE, 0x00, 0x03);

        assertEquals(0, cpu.irq());
        run(1);
        assertEquals(7, cpu.irq());
        assertEquals(0x0300, cpu.pc());
    }

    @Test
    void nmiIgnoresTheMask() {
        program();
        poke(0xFFFA, 0x00, 0x04);

        assertEquals(7, cpu.nmi());
        assertEquals(0x0400, cpu.pc());
    }
}
