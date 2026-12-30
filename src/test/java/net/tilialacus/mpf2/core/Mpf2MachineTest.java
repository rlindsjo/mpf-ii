package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;

class Mpf2MachineTest {

    @Test
    void powerCycleEmptiesRamAndTheSwitches() {
        Mpf2Machine machine = new Mpf2Machine(new SystemRom(new byte[SystemRom.SIZE]));
        machine.bus().write(0x0080, 0xAA);
        machine.bus().write(0x4000, 0xBB);
        machine.bus().write(0xC051, 0); // black and white

        machine.powerCycle();

        assertEquals(0, machine.bus().read(0x0080));
        assertEquals(0, machine.bus().read(0x4000));
        assertFalse(machine.bus().switches().monochrome());
    }

    /** A ROM that counts in X forever: INX / JMP $D000, each pass 5 cycles. */
    private static Mpf2Machine counting() {
        byte[] image = new byte[SystemRom.SIZE];
        int[] code = {0xE8, 0x4C, 0x00, 0xD0};
        for (int i = 0; i < code.length; i++) {
            image[0x1000 + i] = (byte) code[i];
        }
        image[0x3FFD] = (byte) 0xD0; // reset vector $D000
        return new Mpf2Machine(new SystemRom(image));
    }

    @Test
    void startsAtTheRomsResetVector() {
        assertEquals(0xD000, counting().cpu().pc());
    }

    @Test
    void overrunIsPaidBackSoTheAverageRateHolds() {
        Mpf2Machine machine = counting();

        for (int i = 0; i < 100; i++) {
            machine.run(1);
        }

        assertEquals(20, machine.cpu().x()); // 100 cycles at 5 per pass
    }

    @Test
    void resetRestartsAndClearsSwitches() {
        Mpf2Machine machine = counting();
        machine.run(7);
        machine.bus().read(0xC055);

        machine.reset();

        assertEquals(0xD000, machine.cpu().pc());
        assertFalse(machine.bus().switches().pageTwo());
    }
}
