package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class HiResTest {

    private final Mpf2Bus bus = new Mpf2Bus(TestRoms.patterned());
    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];

    private boolean pixel(int x, int y) {
        return pixels[y * HiRes.WIDTH + x];
    }

    @Test
    void rowsAreInterleaved() {
        assertEquals(0x2000, HiRes.rowAddress(0x2000, 0));
        assertEquals(0x2400, HiRes.rowAddress(0x2000, 1));
        assertEquals(0x2080, HiRes.rowAddress(0x2000, 8));
        assertEquals(0x2028, HiRes.rowAddress(0x2000, 64));
        assertEquals(0x3FD0, HiRes.rowAddress(0x2000, 191));
    }

    @Test
    void bitZeroIsTheLeftmostPixelAndBitSevenIsNotDrawn() {
        bus.write(0x2001, 0x81);

        HiRes.decode(bus, pixels);

        assertTrue(pixel(7, 0));
        assertFalse(pixel(8, 0));
        assertFalse(pixel(14, 0));
    }

    @Test
    void reachesTheBottomRightCorner() {
        bus.write(0x3FD0 + 39, 0x40);

        HiRes.decode(bus, pixels);

        assertTrue(pixel(279, 191));
    }

    @Test
    void showsPageTwoWhenSelected() {
        bus.write(0xA000, 0x01);
        HiRes.decode(bus, pixels);
        assertFalse(pixel(0, 0));

        bus.read(0xC055);
        HiRes.decode(bus, pixels);
        assertTrue(pixel(0, 0));
    }
}
