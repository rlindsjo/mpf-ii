package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CpuRegisterTest extends CpuTestBase {

    @Test
    void pushedValuesArePulledInReverseOrder() {
        program(0xA9, 0x11, 0x48, 0xA9, 0x22, 0x48, 0x68, 0xAA, 0x68);

        run(7);

        assertEquals(0x22, cpu.x());
        assertEquals(0x11, cpu.a());
        assertEquals(0xFD, cpu.sp());
    }

    @Test
    void phpPushesBreakSetButPlpDoesNotKeepIt() {
        program(0x38, 0x08, 0x18, 0x28);

        run(2);
        assertEquals(0x35, memory.read(0x01FD));
        run(2);
        assertEquals(0x25, cpu.status());
    }

    @Test
    void incrementAndDecrementWrap() {
        program(0xC6, 0x10, 0xE6, 0x10);

        run(1);
        assertEquals(0xFF, memory.read(0x10));
        run(1);
        assertEquals(0x00, memory.read(0x10));
        assertEquals(true, flag('Z'));
    }

    @Test
    void logicCombinesWithTheAccumulator() {
        program(0xA9, 0x0F, 0x09, 0x30, 0x29, 0x35, 0x49, 0xFF);

        run(4);

        assertEquals(0xCA, cpu.a());
    }

    @Test
    void bitCopiesTheTopBitsOfMemory() {
        program(0xA9, 0x01, 0x24, 0x10);
        poke(0x10, 0xC0);

        run(2);

        assertEquals(true, flag('Z'));
        assertEquals(true, flag('N'));
        assertEquals(true, flag('V'));
    }
}
