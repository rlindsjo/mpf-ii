package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Boots the real ROM; skipped when it is not available. */
class BootTest {

    @Test
    void romBootsAndDrawsOnTheScreen() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        Mpf2Machine machine = new Mpf2Machine(rom.get());

        machine.run(3L * Mpf2Machine.CLOCK_HZ);

        boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
        HiRes.decode(machine.bus(), pixels);
        int lit = 0;
        for (boolean pixel : pixels) {
            lit += pixel ? 1 : 0;
        }
        // Some text, not a blank or garbage-filled screen.
        assertTrue(lit > 20 && lit < pixels.length / 4, "lit pixels: " + lit);
    }
}
