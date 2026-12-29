package net.tilialacus.mpf2.app;

import net.tilialacus.mpf2.core.Bus;
import net.tilialacus.mpf2.core.HiRes;

/** A border and diagonal, shown until there is a CPU to run the ROM. */
final class TestPattern {

    private TestPattern() {
    }

    static void draw(Bus bus) {
        for (int x = 0; x < HiRes.WIDTH; x++) {
            plot(bus, x, 0);
            plot(bus, x, HiRes.HEIGHT - 1);
        }
        for (int y = 0; y < HiRes.HEIGHT; y++) {
            plot(bus, 0, y);
            plot(bus, HiRes.WIDTH - 1, y);
            plot(bus, y * (HiRes.WIDTH - 1) / (HiRes.HEIGHT - 1), y);
        }
    }

    private static void plot(Bus bus, int x, int y) {
        int address = HiRes.rowAddress(0x2000, y) + x / 7;
        bus.write(address, bus.read(address) | (1 << (x % 7)));
    }
}
