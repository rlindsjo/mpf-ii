package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SoftSwitchTest {

    private final Mpf2Bus bus = new Mpf2Bus(TestRoms.patterned());
    private final SoftSwitches switches = bus.switches();

    @Test
    void readsAndWritesBothFlipSwitches() {
        bus.read(0xC055);
        assertTrue(switches.pageTwo());

        bus.write(0xC054, 0);
        assertFalse(switches.pageTwo());
    }

    @Test
    void decodesEachSwitchAddress() {
        bus.read(0xC051);
        bus.read(0xC05F);

        assertTrue(switches.monochrome());
        assertTrue(switches.ctrlReadEnabled());
        assertFalse(switches.pageTwo());
        assertFalse(switches.ramBank());
    }

    @Test
    void banksRamOverTheRom() {
        bus.read(0xC05B);
        bus.write(0xD000, 0x55);
        assertEquals(0x55, bus.read(0xD000));

        bus.read(0xC05A);
        assertEquals(TestRoms.valueAt(0xD000), bus.read(0xD000));
    }

    @Test
    void resetClearsAllSwitches() {
        bus.read(0xC055);
        bus.read(0xC05B);

        switches.reset();

        assertFalse(switches.pageTwo());
        assertFalse(switches.ramBank());
    }
}
