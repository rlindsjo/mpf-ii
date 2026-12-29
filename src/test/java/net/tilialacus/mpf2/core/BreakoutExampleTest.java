package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Plays {@code examples/breakout.bas} on the ROM; skipped without it. */
class BreakoutExampleTest {

    private Mpf2Machine machine;
    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];

    private void run(double seconds) {
        machine.run((long) (seconds * Mpf2Machine.CLOCK_HZ));
    }

    private int lit(int fromRow, int toRow) {
        HiRes.decode(machine.bus(), pixels);
        int lit = 0;
        for (int i = fromRow * 8 * HiRes.WIDTH; i < (toRow + 1) * 8 * HiRes.WIDTH; i++) {
            lit += pixels[i] ? 1 : 0;
        }
        return lit;
    }

    /** The left edge of the paddle: the first long run of lit pixels in its row. */
    private int paddle() {
        HiRes.decode(machine.bus(), pixels);
        int start = (22 * 8 + 4) * HiRes.WIDTH;
        for (int x = 0, run = 0; x < HiRes.WIDTH; x++) {
            run = pixels[start + x] ? run + 1 : 0;
            if (run == 21) {
                return x - 20;
            }
        }
        throw new AssertionError("no paddle on the screen");
    }

    @Test
    void thePaddleFollowsTheKeysAndBricksBreak() throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        machine = new Mpf2Machine(rom.get());
        run(2);
        String program = Files.readString(Path.of("examples/breakout.bas")) + "RUN\n";
        PastedText.of(program).strokes().forEach(machine.typist()::type);
        while (machine.typist().pasting()) {
            run(1);
        }
        run(8);
        int bricks = lit(2, 6);
        int start = paddle();

        machine.typist().press(1, Set.of(Key.D));
        run(1);
        machine.typist().release(1);
        run(0.3);
        int moved = paddle();
        run(1);

        assertTrue(moved > start, "paddle went from " + start + " to " + moved);
        assertEquals(moved, paddle(), "the paddle kept going after the key came up");
        run(20);
        assertTrue(lit(2, 6) < bricks, "no brick broke");
    }
}
