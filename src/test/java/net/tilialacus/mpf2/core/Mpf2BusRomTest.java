package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class Mpf2BusRomTest {

    private final Mpf2Bus bus = new Mpf2Bus(TestRoms.patterned());

    @Test
    void mapsRomFromC100ToTheTop() {
        assertEquals(TestRoms.valueAt(0xC100), bus.read(0xC100));
        assertEquals(TestRoms.valueAt(0xFFFC), bus.read(0xFFFC));
        assertEquals(TestRoms.valueAt(0xFFFF), bus.read(0xFFFF));
    }

    @Test
    void ignoresWritesToRom() {
        bus.write(0xD000, 0x55);

        assertEquals(TestRoms.valueAt(0xD000), bus.read(0xD000));
    }
}
