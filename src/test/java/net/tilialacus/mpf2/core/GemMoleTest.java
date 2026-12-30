package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;

import org.junit.jupiter.api.Test;

/** Plays {@code examples/gemmole.asm} on the ROM; skipped without it. */
class GemMoleTest {

    private static final int MAP = 0x5000;
    private static final int WIDE = 40;
    private static final int HIGH = 22;
    private static final int CAVES = 5;

    private static final int EMPTY = 0;
    private static final int DIRT = 1;
    private static final int WALL = 2;
    private static final int STEEL = 3;
    private static final int ROCK = 4;
    private static final int GEM = 6;
    private static final int HIDDEN = 8;
    private static final int EXIT = 9;
    private static final int MOLE = 10;
    private static final int BEETLE = 20;
    private static final int MOTH = 24;

    private AssemblyGame game;

    /** Past the title, in the first cave. */
    private void start() throws IOException {
        game = AssemblyGame.load("examples/gemmole.asm");
        game.run(1.5);
        press(Key.SPACE, 0.3);
        game.run(2);
    }

    /** Gives up a life to get to another cave. */
    private void goTo(int cave) {
        game.machine.bus().write(game.address("cave"), cave);
        press(Key.R, 0.4);
        game.run(4);
    }

    private void press(Key key, double seconds) {
        game.hold(key);
        game.run(seconds);
        game.hold(null);
    }

    private int at(int x, int y) {
        return game.machine.bus().read(MAP + y * WIDE + x) & 0x7F;
    }

    private void set(int x, int y, int what) {
        game.machine.bus().write(MAP + y * WIDE + x, what);
    }

    /** The first cave emptied of everything but dirt, with the mole at 5, 5. */
    private void arena() throws IOException {
        start();
        for (int y = 1; y < HIGH - 1; y++) {
            for (int x = 1; x < WIDE - 1; x++) {
                set(x, y, DIRT);
            }
        }
        place(5, 5);
    }

    private void place(int x, int y) {
        set(x, y, MOLE);
        int address = MAP + y * WIDE + x;
        game.machine.bus().write(game.address("molex"), x);
        game.machine.bus().write(game.address("moley"), y);
        game.machine.bus().write(game.address("molepos"), address & 0xFF);
        game.machine.bus().write(game.address("molepos") + 1, address >> 8);
        game.machine.bus().write(game.address("viewx"), 0);
        game.machine.bus().write(game.address("viewy"), 0);
    }

    @Test
    void theMoleDigsAndTakesGems() throws IOException {
        arena();
        set(6, 5, GEM);

        press(Key.D, 0.1);
        game.run(0.5);

        assertEquals(MOLE, at(6, 5));
        assertEquals(EMPTY, at(5, 5));
        assertEquals(1, game.peek("got"));
        assertEquals(10, game.score());
    }

    @Test
    void spaceReachesWithoutMoving() throws IOException {
        arena();

        game.machine.bus().keyboard().press(Key.SPACE);
        game.machine.bus().keyboard().press(Key.S);
        game.run(0.5);
        game.hold(null);

        assertEquals(MOLE, at(5, 5));
        assertEquals(EMPTY, at(5, 6));
    }

    @Test
    void aRockHeldUpIsSafeUntilTheMoleStepsDownAndStays() throws IOException {
        arena();
        set(5, 4, ROCK);
        set(5, 6, EMPTY);
        set(5, 7, EMPTY);
        game.run(1);
        assertEquals(ROCK, at(5, 4), "resting on the mole");

        set(5, 4, EMPTY);
        set(5, 2, ROCK);
        set(5, 3, EMPTY);
        set(5, 4, EMPTY);
        game.run(5);

        assertEquals(2, game.peek("lives"), "a falling one kills");
    }

    @Test
    void rocksRollOffEachOther() throws IOException {
        arena();
        set(10, 10, ROCK);
        set(10, 9, ROCK);
        set(9, 9, EMPTY);
        set(9, 10, EMPTY);
        set(9, 11, DIRT);

        game.run(1);

        assertEquals(EMPTY, at(10, 9));
        assertEquals(ROCK, at(9, 10));
    }

    @Test
    void theMolePushesARockSideways() throws IOException {
        arena();
        set(6, 5, ROCK);
        set(7, 5, EMPTY);

        press(Key.D, 4);

        assertTrue(at(6, 5) != ROCK, "pushed");
    }

    private void crush(int creature) throws IOException {
        arena();
        // No room for it to walk away once the rock has started down.
        set(20, 13, creature);
        set(20, 11, ROCK);
        set(20, 12, EMPTY);
        game.run(2);
    }

    @Test
    void aCrushedBeetleLeavesNothing() throws IOException {
        crush(BEETLE);

        for (int y = 12; y <= 14; y++) {
            for (int x = 19; x <= 21; x++) {
                assertEquals(EMPTY, at(x, y), x + "," + y);
            }
        }
    }

    @Test
    void aCrushedMothLeavesGems() throws IOException {
        crush(MOTH);

        int gems = 0;
        for (int y = 9; y < HIGH - 1; y++) {
            for (int x = 1; x < WIDE - 1; x++) {
                gems += at(x, y) == GEM ? 1 : 0;
            }
        }
        assertTrue(gems >= 6, "gems " + gems);
    }

    @Test
    void enoughGemsOpenTheWayToTheNextCave() throws IOException {
        arena();
        set(6, 5, GEM);
        set(8, 5, HIDDEN);
        game.machine.bus().write(game.address("got"), 0x09);
        press(Key.D, 0.1);
        game.run(0.5);
        assertEquals(EXIT, at(8, 5));

        press(Key.D, 0.1);
        game.run(0.3);
        press(Key.D, 0.1);
        game.run(8);

        assertEquals(1, game.peek("cave"));
        assertEquals(3, game.peek("lives"));
        assertTrue(game.score() > 100, "a point for each second left, " + game.score());
    }

    @Test
    void everyCaveCanBeFinishedAndWaitsForThePlayer() throws IOException {
        start();
        for (int cave = 0; cave < CAVES; cave++) {
            game.machine.bus().write(game.address("lives"), 9);
            goTo(cave);
            int lives = game.peek("lives");

            // What walls and steel do not shut off; rocks can be got out of the way.
            boolean[] seen = new boolean[WIDE * HIGH];
            Deque<Integer> next = new ArrayDeque<>();
            next.add(game.peek("moley") * WIDE + game.peek("molex"));
            int gems = 0;
            int moths = 0;
            boolean exit = false;
            while (!next.isEmpty()) {
                int cell = next.pop();
                if (seen[cell]) {
                    continue;
                }
                seen[cell] = true;
                int what = at(cell % WIDE, cell / WIDE);
                if (what == WALL || what == STEEL) {
                    continue;
                }
                gems += what == GEM ? 1 : 0;
                moths += what >= MOTH ? 1 : 0;
                exit |= what == HIDDEN;
                next.add(cell - 1);
                next.add(cell + 1);
                next.add(cell - WIDE);
                next.add(cell + WIDE);
            }
            int need = Integer.parseInt(Integer.toHexString(game.peek("need")));
            assertTrue(exit, "exit of cave " + (cave + 1));
            assertTrue(gems + 9 * moths >= need * 5 / 4,
                    "cave " + (cave + 1) + " has " + gems + " gems and " + moths + " moths for " + need);

            game.run(15);
            assertEquals(lives, game.peek("lives"), "standing still in cave " + (cave + 1));
        }
    }

    @Test
    void onlyChangesAreDrawnAndTheScreenKeepsUp() throws IOException {
        arena();
        for (int x = 3; x < 36; x += 4) {
            set(x, 9, ROCK);
            set(x + 1, 3, WALL);
        }
        press(Key.D, 4);
        press(Key.S, 1.5);
        game.run(1);
        assertTrue(game.peek("viewx") > 5 && game.peek("viewy") > 0, "the view follows");
        boolean[] shown = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
        HiRes.decode(game.machine.bus(), shown);

        for (int i = 0; i < 20 * 11; i++) {
            game.machine.bus().write(0x5600 + i, 0xFF);
        }
        game.run(1);
        boolean[] redrawn = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
        HiRes.decode(game.machine.bus(), redrawn);

        int view = 16 * HiRes.WIDTH; // below the status lines
        assertArrayEquals(java.util.Arrays.copyOfRange(redrawn, view, redrawn.length),
                java.util.Arrays.copyOfRange(shown, view, shown.length));
    }

    @Test
    void diggingIsHeard() throws IOException {
        arena();
        game.hold(Key.D);

        assertTrue(game.heard(1));
    }
}
