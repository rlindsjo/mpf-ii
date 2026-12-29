package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CpuShiftTest extends CpuTestBase {

    @Test
    void shiftsMoveTheLostBitIntoCarry() {
        program(0xA9, 0x81, 0x0A, 0xA9, 0x01, 0x4A);

        run(2);
        assertEquals(0x02, cpu.a());
        assertEquals(true, flag('C'));
        run(2);
        assertEquals(0x00, cpu.a());
        assertEquals(true, flag('C'));
    }

    @Test
    void rotatesFeedCarryBackIn() {
        program(0x38, 0x26, 0x10, 0x38, 0x66, 0x11);

        run(4);

        assertEquals(0x01, memory.read(0x10));
        assertEquals(0x80, memory.read(0x11));
    }
}
