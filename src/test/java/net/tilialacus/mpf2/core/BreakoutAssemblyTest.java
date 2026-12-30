package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/** Plays {@code examples/breakout.asm} on the ROM; skipped without it. */
class BreakoutAssemblyTest {

    /** The program under test. */
    AssemblyGame load() throws IOException {
        return AssemblyGame.load("examples/breakout.asm");
    }

    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
    private AssemblyGame game;

    private void start() throws IOException {
        game = load();
        for (int i = 0; i < 1000 && game.peek("left") != 90; i++) {
            game.run(0.01);
        }
        game.run(1.5); // the "get ready" pause, when no keys are read
    }

    /** How many moves the test player gets to clear the wall, 50 a second. */
    int patience() {
        return 30_000;
    }

    /** The paddle's left edge and width as drawn. */
    private int[] paddle() {
        HiRes.decode(game.machine.bus(), pixels);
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
            game.hold(key);
            game.run(3);
            game.hold(null);
            game.run(0.1);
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
        for (int i = 0; i < patience() && game.peek("left") > 0 && game.peek("lives") > 0; i++) {
            game.run(0.02);
            int aim = game.peek("bx") - 17 + ((i / 400) % 5 - 2) * 5; // well inside the edges
            int target = Math.max(0, Math.min(217, aim));
            int px = game.peek("px");
            game.hold(px > target + 3 ? Key.A : px < target - 3 ? Key.D : null);
        }
        game.hold(null);

        assertEquals(0, game.peek("left"), "bricks left, with lives " + game.peek("lives"));
        assertEquals(900, game.score(), "90 bricks make 900");
        assertTrue(game.peek("lives") > 0);
    }

    @ParameterizedTest
    @EnumSource(TvStandard.class)
    void withTheFloatingBusEveryPictureHasTheBallAndSetsThePace(TvStandard television) throws IOException {
        start();
        game.machine.setTvStandard(television);
        game.machine.setFloatingBus(true);
        // It gave up while there was nothing to see, so start it again.
        game.machine.bus().write(game.address("synced"), 1);
        game.run(0.2);

        // Picture by picture, with the paddle kept under the ball, count the
        // steps as they happen: one for each arrival at "move".
        int pictures = 100;
        int without = 0;
        int steps = 0;
        int move = game.address("move");
        for (int picture = 0, previous = 0; picture < pictures; picture++) {
            int target = Math.max(0, Math.min(217, game.peek("bx") - 17));
            int px = game.peek("px");
            game.hold(px > target + 3 ? Key.A : px < target - 3 ? Key.D : null);
            for (int cycle = 0; cycle < television.lines * Beam.CYCLES_PER_LINE; cycle++) {
                game.machine.run(1);
                int pc = game.machine.cpu().pc();
                steps += pc == move && previous != move ? 1 : 0;
                previous = pc;
            }
            HiRes.decode(game.machine.screen().video(), pixels);
            int by = game.peek("by");
            if (by > 70 && by < 160 && !ballOnScreen()) {
                without++;
            }
        }

        assertEquals(3, game.peek("lives"), "the ball was lost, which pauses the game");
        assertEquals(1, game.peek("synced"));
        assertEquals(0, without, "pictures without the ball");
        assertTrue(steps > pictures * 9 / 10, "steps in " + pictures + " pictures: " + steps);
    }

    /** Any lit dot between the bricks and the paddle. */
    private boolean ballOnScreen() {
        for (int y = 60; y < 170; y++) {
            for (int x = 14; x < 266; x++) {
                if (pixels[y * HiRes.WIDTH + x]) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void withoutItTheGameGivesUpWaitingAndTimesItself() throws IOException {
        start();

        assertEquals(0, game.peek("synced"));
    }

    @Test
    void missingThreeBallsEndsTheGame() throws IOException {
        start();
        game.hold(Key.A);
        game.run(60);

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
        game.run(0.5);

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
