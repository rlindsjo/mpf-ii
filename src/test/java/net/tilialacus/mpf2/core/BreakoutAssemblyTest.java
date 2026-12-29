package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import org.junit.jupiter.api.Test;

/** Plays {@code examples/breakout.asm} on the ROM; skipped without it. */
class BreakoutAssemblyTest {

    private Mpf2Machine machine;
    private Program program;
    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];

    private void start() throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        machine = new Mpf2Machine(rom.get());
        program = Assembler.assemble(Files.readString(Path.of("examples/breakout.asm")));
        run(2);
        for (int i = 0; i < program.code().length; i++) {
            machine.bus().write(program.origin() + i, program.code()[i] & 0xFF);
        }
        String go = "CALL -159\n%04XG\n".formatted(program.origin());
        PastedText.of(go).strokes().forEach(machine.typist()::type);
        for (int i = 0; i < 1000 && peek("left") != 90; i++) {
            run(0.01);
        }
        run(1.5); // the "get ready" pause, when no keys are read
    }

    private void run(double seconds) {
        machine.run((long) (seconds * Mpf2Machine.CLOCK_HZ));
    }

    private int peek(String name) {
        return machine.bus().read(program.symbols().get(name));
    }

    /** Straight onto the matrix: the typist paces keys for a human, too slowly for this player. */
    private void hold(Key key) {
        machine.bus().keyboard().releaseAll();
        if (key != null) {
            machine.bus().keyboard().press(key);
        }
    }

    /** The paddle's left edge and width as drawn. */
    private int[] paddle() {
        HiRes.decode(machine.bus(), pixels);
        int row = 178 * HiRes.WIDTH;
        int left = -1;
        int width = 0;
        for (int x = 14; x < 266; x++) {
            if (pixels[row + x]) {
                left = left < 0 ? x : left;
                width++;
            }
        }
        return new int[] {left, width};
    }

    @Test
    void thePaddleMovesByPixelsAndStopsAtBothWalls() throws IOException {
        start();
        for (Key key : new Key[] {Key.A, Key.D, Key.A}) {
            hold(key);
            run(3);
            hold(null);
            run(0.1);
            int[] paddle = paddle();
            assertEquals(35, paddle[1], "width after " + key);
            assertEquals(key == Key.A ? 14 : 14 + 217, paddle[0], "left edge after " + key);
        }
    }

    /**
     * A player that stays under the ball, shifting where it lands to vary the
     * angle, has to clear the wall.
     */
    @Test
    void theWallCanBeCleared() throws IOException {
        start();
        for (int i = 0; i < 30_000 && peek("left") > 0 && peek("lives") > 0; i++) {
            run(0.02);
            int aim = peek("bx") - 17 + ((i / 400) % 5 - 2) * 5; // well inside the edges
            int target = Math.max(0, Math.min(217, aim));
            int px = peek("px");
            hold(px > target + 3 ? Key.A : px < target - 3 ? Key.D : null);
        }
        hold(null);

        assertEquals(0, peek("left"), "bricks left, with lives " + peek("lives"));
        assertEquals(0x09, machine.bus().read(program.symbols().get("score") + 1), "90 bricks make 900");
        assertTrue(peek("lives") > 0);
    }

    @Test
    void missingThreeBallsEndsTheGame() throws IOException {
        start();
        hold(Key.A);
        run(60);

        assertEquals(0, peek("lives"));
    }
}
