package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

class WormAssemblyTest {

    /** The program under test. */
    AssemblyGame load() throws IOException {
        return AssemblyGame.load("examples/worm.asm");
    }

    private static final int UP = 1;
    private static final int RIGHT = 2;
    private static final int LEFT = 4;
    private static final int WALL = 5;
    private static final int FRUIT = 6;

    private AssemblyGame game;

    /** Waiting for a key, with the board drawn. */
    private void start() throws IOException {
        game = load();
        game.run(1);
    }

    /** Where the board keeps a cell. */
    int at(int x, int y) {
        return 0x5000 + y * 64 + x;
    }

    final int address(String name) {
        return game.address(name);
    }

    private int cell(int x, int y) {
        return game.machine.bus().read(at(x, y));
    }

    private void cell(int x, int y, int value) {
        game.machine.bus().write(at(x, y), value);
    }

    /** Runs until the game next starts to wait between steps, one step on. */
    private void step() {
        int target = game.address("step");
        int previous = game.machine.cpu().pc();
        for (int i = 0; i < 2_000_000; i++) {
            game.machine.run(1); // at most one instruction, sometimes none
            int pc = game.machine.cpu().pc();
            if (pc == target && previous != target) {
                return;
            }
            previous = pc;
        }
        throw new AssertionError("no further step");
    }

    /** Presses the key and returns just before the first step in that direction. */
    private void begin(Key key) {
        game.hold(key);
        step();
        game.hold(null);
    }

    private int wormCells() {
        int cells = 0;
        for (int y = 0; y < 24; y++) {
            for (int x = 0; x < 40; x++) {
                int value = cell(x, y);
                cells += value >= UP && value <= LEFT ? 1 : 0;
            }
        }
        return cells;
    }

    private void removeFruit() {
        cell(game.peek("fruitx"), game.peek("fruity"), 0);
    }

    @Test
    void waitsForAKeyInsideItsWalls() throws IOException {
        start();
        game.run(3);

        assertEquals(20, game.peek("headx"));
        assertEquals(12, game.peek("heady"));
        assertEquals(WALL, cell(0, 12));
        assertEquals(WALL, cell(39, 12));
        assertEquals(WALL, cell(20, 1));
        assertEquals(WALL, cell(20, 23));
    }

    @Test
    void movesTheWayTheKeysSayButNeverStraightBack() throws IOException {
        start();
        begin(Key.RIGHT);
        removeFruit();
        step();
        assertEquals(21, game.peek("headx"));

        game.hold(Key.A); // back the way it came
        step();
        assertEquals(22, game.peek("headx"));

        game.hold(Key.W);
        step();
        assertEquals(22, game.peek("headx"));
        assertEquals(11, game.peek("heady"));
    }

    /** Whether a screen line of a cell has any dot. */
    private boolean lit(int x, int line) {
        return game.machine.bus().read(HiRes.rowAddress(0x2000, line) + x) != 0;
    }

    @Test
    void theBodyIsUnbrokenUpAndDownAlsoAfterATurn() throws IOException {
        start();
        begin(Key.W);
        removeFruit();
        step();
        step();
        game.hold(Key.D);
        step();

        // The worm goes up column 20 from row 12 to row 10, then right.
        assertEquals(21, game.peek("headx"));
        for (int line = 10 * 8 + 1; line < 12 * 8 + 7; line++) {
            assertTrue(lit(20, line), "gap at line " + line);
        }
        assertTrue(!lit(20, 10 * 8), "joined upwards where it turned");
    }

    @Test
    void startsFourLongAndGrowsOnFruit() throws IOException {
        start();
        begin(Key.D);
        removeFruit();
        for (int i = 0; i < 6; i++) {
            step();
        }
        assertEquals(4, wormCells());

        int next = game.peek("headx") + 1;
        cell(next, 12, FRUIT);
        step();
        assertEquals(10, game.score());
        assertEquals(FRUIT, cell(game.peek("fruitx"), game.peek("fruity")));
        assertTrue(game.peek("delay") < 90, "no quicker");
        removeFruit(); // wherever the next one landed, it must not be eaten too
        for (int i = 0; i < 4; i++) {
            step();
        }

        assertEquals(7, wormCells());
    }

    @Test
    void eatingAFruitIsHeard() throws IOException {
        start();
        begin(Key.D);
        removeFruit();
        assertFalse(game.heard(0.3), "moving is silent");

        cell(game.peek("headx") + 1, 12, FRUIT);

        assertTrue(game.heard(0.5));
    }

    @Test
    void aFruitLandsInsideTheWallsAndNotOnTheWorm() throws IOException {
        start();
        begin(Key.D);

        int x = game.peek("fruitx");
        int y = game.peek("fruity");

        assertTrue(x >= 1 && x <= 38 && y >= 2 && y <= 22, x + "," + y);
        assertEquals(FRUIT, cell(x, y));
    }

    @Test
    void theWallEndsTheGameAndSpaceStartsANewOne() throws IOException {
        start();
        begin(Key.D);
        removeFruit();
        game.run(6);
        assertEquals(1, game.peek("dead"));
        assertEquals(39, game.peek("headx"));

        game.hold(Key.SPACE);
        game.run(0.1);
        game.hold(null);
        game.run(1);

        assertEquals(0, game.peek("dead"));
        assertEquals(20, game.peek("headx"));
    }

    @Test
    void runningIntoItselfEndsTheGame() throws IOException {
        start();
        begin(Key.D);
        removeFruit();
        game.machine.bus().write(game.address("grow"), 6);
        for (int i = 0; i < 6; i++) {
            step();
        }
        for (Key key : new Key[] {Key.S, Key.A}) {
            game.hold(key);
            step();
        }
        assertEquals(0, game.peek("dead"));

        game.hold(Key.W);
        game.run(0.3);

        assertEquals(1, game.peek("dead"));
        assertNotEquals(WALL, cell(game.peek("headx"), game.peek("heady")));
        assertNotEquals(RIGHT, game.peek("dir"));
        assertEquals(UP, game.peek("dir"));
    }
}
