package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

/** Plays {@code examples/breakout_text.asm} on the ROM; skipped without it. */
class BreakoutTextAssemblyTest {

    /** The program under test. */
    AssemblyGame load() throws IOException {
        return AssemblyGame.load("examples/breakout_text.asm");
    }

    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
    private AssemblyGame game;

    private void start() throws IOException {
        game = load();
        // The paddle is drawn last, after clearing the screen and building the wall.
        for (int i = 0; i < 200 && !paddle().contains("#####"); i++) {
            game.run(0.05);
        }
        game.run(0.2);
    }

    /** The character columns that are solid in the paddle's row. */
    private String paddle() {
        HiRes.decode(game.machine.bus(), pixels);
        StringBuilder row = new StringBuilder();
        for (int column = 0; column < 40; column++) {
            row.append(pixels[(22 * 8 + 4) * HiRes.WIDTH + column * 7 + 3] ? '#' : '.');
        }
        return row.toString();
    }

    @Test
    void thePaddleStopsAtBothEdgesAndLeavesNoTrail() throws IOException {
        start();

        game.hold(Key.A);
        game.run(3);
        assertEquals("#####" + ".".repeat(35), paddle());

        game.hold(Key.D);
        game.run(3);
        assertEquals(".".repeat(35) + "#####", paddle());
    }

    @Test
    void aPlayerBreaksBricksAndScoresForEach() throws IOException {
        start();

        for (int i = 0; i < 1500; i++) {
            game.run(0.02);
            int target = game.peek("bx") - 2;
            int px = game.peek("px");
            game.hold(px > target + 1 ? Key.A : px < target - 1 ? Key.D : null);
        }

        int broken = 180 - game.peek("left");
        assertTrue(broken > 10, "bricks broken: " + broken);
        assertEquals(broken * 10, game.score());
    }

    @Test
    void missingThreeBallsEndsTheGame() throws IOException {
        start();

        game.hold(Key.A);
        game.run(30);

        assertEquals(0, game.peek("lives"));
    }

    @Test
    void spaceStartsANewGameAfterGameOver() throws IOException {
        start();
        game.hold(Key.A);
        game.run(60);
        assertEquals(0, game.peek("lives"));

        game.hold(null);
        game.run(1);
        assertEquals(0, game.peek("lives"), "it waits for Space");
        game.hold(Key.SPACE);
        game.run(0.1);
        game.hold(null);
        game.run(1.5);

        assertEquals(3, game.peek("lives"));
    }

    @Test
    void theBallIsHeard() throws IOException {
        start();

        assertTrue(game.heard(5));
    }

    @Test
    void theArrowKeysMoveThePaddleToo() throws IOException {
        start();
        int from = game.peek("px");

        game.hold(Key.LEFT);
        game.run(0.3);
        int left = game.peek("px");
        game.hold(Key.RIGHT);
        game.run(0.3);

        assertTrue(left < from, "left arrow: " + from + " to " + left);
        assertTrue(game.peek("px") > left, "right arrow");
    }
}
