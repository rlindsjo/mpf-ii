package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class BeamTest {

    private final Mpf2Bus bus = new Mpf2Bus(new SystemRom(new byte[SystemRom.SIZE]));
    private final Beam beam = new Beam(bus);

    private void scan(int lines) {
        beam.advance(lines * Beam.CYCLES_PER_LINE);
    }

    private int shown(int y) {
        return beam.video()[y * 40];
    }

    private void write(int y, int value) {
        bus.write(HiRes.rowAddress(0x2000, y), value);
    }

    @Test
    void aLineIsTakenWhenTheBeamPassesIt() {
        write(0, 1);
        write(100, 2);

        scan(50);

        assertEquals(1, shown(0));
        assertEquals(0, shown(100));
    }

    @Test
    void aChangeBehindTheBeamWaitsForTheNextPicture() {
        scan(50);
        write(10, 3);
        scan(100);
        assertEquals(0, shown(10));

        scan(TvStandard.PAL.lines - 100);

        assertEquals(3, shown(10));
    }

    @Test
    void itTellsWhichByteIsOnItsWayToTheScreen() {
        bus.write(HiRes.rowAddress(0x2000, 2) + 7, 0x55);
        bus.setFloating(beam::fetching);

        scan(2);
        assertEquals(0, bus.read(0xC050), "left of the picture");
        beam.advance(Beam.BLANK_CYCLES + 7);

        assertEquals(0x55, bus.read(0xC050));
        assertEquals(0x55, bus.read(0xC030));
        assertEquals(0, bus.read(0xC020));
    }

    @Test
    void aPictureTakesAboutAFiftiethOrASixtiethOfASecond() {
        double cycles = Mpf2Machine.CLOCK_HZ / (double) Beam.CYCLES_PER_LINE;

        assertEquals(50, Math.round(cycles / TvStandard.PAL.lines));
        assertEquals(60, Math.round(cycles / TvStandard.NTSC.lines));
    }

    @Test
    void anAmericanTelevisionStartsOverSooner() {
        beam.setStandard(TvStandard.NTSC);
        scan(1);
        write(0, 3);
        scan(TvStandard.NTSC.lines);

        assertEquals(3, shown(0));
    }
}
