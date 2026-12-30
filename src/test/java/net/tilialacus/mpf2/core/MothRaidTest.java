package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

/** Plays {@code examples/moths.asm} on the ROM; skipped without it. */
class MothRaidTest {

    private static final int COLS = 9;

    private AssemblyGame game;

    /** Past the title, with the swarm drawn. */
    private void start() throws IOException {
        game = AssemblyGame.load("examples/moths.asm");
        game.run(1.5);
        game.hold(Key.SPACE);
        game.run(0.2);
        game.hold(null);
        game.run(0.2);
    }

    private void dead(int moth) {
        game.machine.bus().write(game.address("alive") + moth, 0);
    }

    /** Lit dots in a band of the screen. */
    private int lit(int from, int to) {
        boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
        HiRes.decode(game.machine.bus(), pixels);
        int lit = 0;
        for (int i = from * HiRes.WIDTH; i < to * HiRes.WIDTH; i++) {
            lit += pixels[i] ? 1 : 0;
        }
        return lit;
    }

    private void noDust() {
        for (int i = 0; i < 3; i++) {
            game.machine.bus().write(game.address("bombon") + i, 0);
        }
    }

    @Test
    void theSwarmMovesLeavingNoTrail() throws IOException {
        start();
        int swarm = lit(8, 150);
        int from = game.peek("formx");

        for (int i = 0; i < 100; i++) {
            game.machine.bus().write(game.address("lives"), 3); // dust may fall
            game.run(0.1);
        }

        assertTrue(game.peek("formx") != from || game.peek("formy") > 16);
        // Room for the wings to differ and for three specks of dust.
        assertEquals(swarm, lit(8, 150), 120, "the same moths and no more");
    }

    @Test
    void theLanternMovesAndStopsAtBothSides() throws IOException {
        start();

        game.hold(Key.A);
        game.run(3);
        assertEquals(2, game.peek("px"), 1);
        game.hold(Key.RIGHT);
        game.run(3);
        assertEquals(236, game.peek("px"), 1);
    }

    @Test
    void sparksBurnMothsAndScore() throws IOException {
        start();

        for (int i = 0; i < 100; i++) {
            noDust();
            game.hold(Key.SPACE);
            game.run(0.1);
        }

        int burnt = 45 - game.peek("left");
        assertTrue(burnt >= 3, "burnt " + burnt);
        assertTrue(game.score() >= burnt * 10, "score " + game.score());
    }

    @Test
    void burningThemAllBringsALowerSwarm() throws IOException {
        start();
        for (int moth = 1; moth < 45; moth++) {
            dead(moth);
        }
        game.machine.bus().write(game.address("left"), 1);

        // A player that keeps under the one moth and fires.
        for (int i = 0; i < 1000 && game.peek("wave") == 0; i++) {
            noDust();
            // Held still, as this player does not aim ahead.
            game.machine.bus().write(game.address("formx"), 100);
            game.machine.bus().write(game.address("oldx"), 100);
            int target = 100;
            int px = game.peek("px");
            game.hold(px > target + 2 ? Key.A : px < target - 2 ? Key.D : Key.SPACE);
            game.run(0.02);
        }
        game.hold(null);
        game.run(2);

        assertEquals(1, game.peek("wave"));
        assertEquals(45, game.peek("left"));
        assertEquals(24, game.peek("formy"));
    }

    @Test
    void dustCostsLivesAndThreeEndTheGameUntilSpace() throws IOException {
        start();

        for (int i = 0; i < 1200 && game.peek("lives") > 0; i++) {
            game.run(0.1);
        }
        assertEquals(0, game.peek("lives"));
        game.run(1);
        game.hold(Key.SPACE);
        game.run(0.2);
        game.hold(null);
        game.run(0.2);

        assertEquals(3, game.peek("lives"));
        assertEquals(45, game.peek("left"));
    }

    @Test
    void theGameIsOverWhenTheSwarmComesDown() throws IOException {
        start();
        game.machine.bus().write(game.address("formy"), 96);

        for (int i = 0; i < 600 && game.peek("landed") == 0; i++) {
            noDust();
            game.run(0.1);
        }

        assertEquals(1, game.peek("landed"));
    }

    @Test
    void itIsHeard() throws IOException {
        start();

        assertTrue(game.heard(2));
    }
}
