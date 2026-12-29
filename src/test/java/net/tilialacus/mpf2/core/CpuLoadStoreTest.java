package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CpuLoadStoreTest extends CpuTestBase {

    @Test
    void resetStartsAtTheVector() {
        program();

        assertEquals(ORIGIN, cpu.pc());
        assertEquals(0xFD, cpu.sp());
    }

    @Test
    void loadSetsZeroAndNegative() {
        program(0xA9, 0x00, 0xA9, 0x80);

        run(1);
        assertEquals(true, flag('Z'));
        run(1);
        assertEquals(true, flag('N'));
        assertEquals(false, flag('Z'));
    }

    @Test
    void zeroPageIndexingWrapsWithinThePage() {
        program(0xA2, 0x02, 0xB5, 0xFF);
        poke(0x0001, 0x42);

        run(2);

        assertEquals(0x42, cpu.a());
    }

    @Test
    void crossingAPageCostsReadsOneCycle() {
        program(0xA2, 0x01, 0xBD, 0xFF, 0x12, 0xBD, 0x00, 0x12);
        run(1);

        assertEquals(5, run(1));
        assertEquals(4, run(1));
    }

    @Test
    void indirectModesFollowZeroPagePointers() {
        program(0xA2, 0x04, 0xA1, 0x10, 0xA0, 0x02, 0x91, 0x20);
        poke(0x0014, 0x00, 0x30);
        poke(0x0020, 0x00, 0x40);
        poke(0x3000, 0x99);

        run(4);

        assertEquals(0x99, memory.read(0x4002));
    }

    @Test
    void unsupportedOpcodesStopWithTheirAddress() {
        program(0x02);

        var error = assertThrows(IllegalStateException.class, cpu::step);

        assertEquals("Unsupported opcode $02 at $0200", error.getMessage());
        assertEquals(ORIGIN, cpu.pc());
    }
}
