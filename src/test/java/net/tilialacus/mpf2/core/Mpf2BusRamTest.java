package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class Mpf2BusRamTest {

    private final Mpf2Bus bus = new Mpf2Bus(TestRoms.patterned());

    @Test
    void readsBackWrittenRamAcrossTheWholeRange() {
        bus.write(0x0000, 0x11);
        bus.write(0xBFFF, 0x22);

        assertEquals(0x11, bus.read(0x0000));
        assertEquals(0x22, bus.read(0xBFFF));
    }

    @Test
    void truncatesValuesToBytesAndAddressesTo16Bits() {
        bus.write(0x10300, 0x1FF);

        assertEquals(0xFF, bus.read(0x0300));
    }
}
