package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class CpuArithmeticTest extends CpuTestBase {

    @Test
    void addSetsCarryAndSignedOverflow() {
        program(0x18, 0xA9, 0x50, 0x69, 0x50, 0x69, 0x60);

        run(3);
        assertEquals(0xA0, cpu.a());
        assertEquals(true, flag('V'));
        assertEquals(false, flag('C'));
        run(1);
        assertEquals(0x00, cpu.a());
        assertEquals(true, flag('C'));
    }

    @Test
    void subtractBorrowsWhenCarryIsClear() {
        program(0x18, 0xA9, 0x10, 0xE9, 0x01);

        run(3);

        assertEquals(0x0E, cpu.a());
        assertEquals(true, flag('C'));
    }

    @Test
    void decimalAddCarriesBetweenDigits() {
        program(0xF8, 0x18, 0xA9, 0x58, 0x69, 0x46);

        run(4);

        assertEquals(0x04, cpu.a());
        assertEquals(true, flag('C'));
    }

    @Test
    void decimalSubtractBorrowsBetweenDigits() {
        program(0xF8, 0x38, 0xA9, 0x12, 0xE9, 0x21);

        run(4);

        assertEquals(0x91, cpu.a());
        assertEquals(false, flag('C'));
    }

    @Test
    void compareSetsCarryWhenTheRegisterIsNotSmaller() {
        program(0xA2, 0x10, 0xE0, 0x10, 0xE0, 0x11);

        run(2);
        assertEquals(true, flag('C'));
        assertEquals(true, flag('Z'));
        run(1);
        assertEquals(false, flag('C'));
        assertEquals(true, flag('N'));
    }
}
