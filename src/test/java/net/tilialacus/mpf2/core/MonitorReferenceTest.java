package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.Set;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Holds {@code docs/monitor.md} to the ROM: its routines and commands. Skipped without it. */
class MonitorReferenceTest {

    private BasicConsole console;
    private Mpf2Machine machine;
    private final StringBuilder printed = new StringBuilder();
    private long cycles;

    @TempDir
    Path directory;

    @BeforeEach
    void boot() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        console = new BasicConsole(rom.get());
        machine = console.machine;
    }

    /** JSRs to a routine with the registers set, and runs until it returns. */
    private void call(int routine, int a, int x, int y) {
        Program stub = Assembler.assemble("""
                .org $0300
                LDA #%d
                LDX #%d
                LDY #%d
                JSR %d
                done: JMP done
                """.formatted(a, x, y, routine));
        for (int i = 0; i < stub.code().length; i++) {
            machine.bus().write(stub.origin() + i, stub.code()[i] & 0xFF);
        }
        printed.setLength(0);
        cycles = 0;
        machine.cpu().setPc(stub.origin());
        for (int previous = 0; machine.cpu().pc() != stub.symbols().get("done"); ) {
            cycles += machine.cpu().step();
            int pc = machine.cpu().pc();
            if (pc == 0xFDED && previous != pc) {
                printed.append((char) (machine.cpu().a() & 0x7F));
            }
            previous = pc;
            assertTrue(cycles < 5_000_000, "did not return");
        }
    }

    private int peek(int address) {
        return machine.bus().read(address);
    }

    @Test
    void theHexAndSpacePrintingRoutines() {
        call(0xFDDA, 0x3F, 0, 0);
        assertEquals("3F", printed.toString());
        call(0xFDE3, 0xAC, 0, 0);
        assertEquals("C", printed.toString());
        call(0xF941, 0x12, 0x34, 0);
        assertEquals("1234", printed.toString());
        call(0xF948, 0, 0, 0);
        assertEquals("   ", printed.toString());
        call(0xF94A, 0, 5, 0);
        assertEquals("     ", printed.toString());
        call(0xFD8E, 0, 0, 0);
        assertEquals("\r", printed.toString());
        call(0xFF2D, 0, 0, 0);
        assertTrue(printed.toString().startsWith("ERR"), printed.toString());
    }

    @Test
    void inverseNormalAndTheDelay() {
        call(0xFE80, 0, 0, 0);
        assertEquals(0x7F, peek(0x32));
        assertEquals(0x7F, machine.cpu().y());
        call(0xFE84, 0, 0, 0);
        assertEquals(0, peek(0x32));

        call(0xFCA8, 100, 7, 9);
        long formula = (26 + 27 * 100 + 5 * 100 * 100) / 2;
        assertTrue(Math.abs(cycles - formula) < 30, cycles + " cycles, formula " + formula);
        assertEquals(0, machine.cpu().a());
        assertEquals(7, machine.cpu().x());
        assertEquals(9, machine.cpu().y());
    }

    private int colourAt(int column, int row) {
        call(0xF869, row, 0, column);
        return machine.cpu().a();
    }

    @Test
    void theLowResolutionRoutines() {
        call(0xF832, 0, 0, 0);
        call(0xF864, 5, 0, 0);
        call(0xF800, 10, 0, 3);
        assertEquals(5, colourAt(3, 10));

        machine.bus().write(0x2C, 9);
        call(0xF819, 20, 0, 4);
        assertEquals(5, colourAt(4, 20));
        assertEquals(5, colourAt(9, 20));
        assertEquals(0, colourAt(10, 20));

        machine.bus().write(0x2D, 30);
        call(0xF828, 25, 0, 12);
        assertEquals(5, colourAt(12, 30));
        assertEquals(0, colourAt(12, 31));

        call(0xF85F, 0, 0, 0);
        assertEquals(0x08, peek(0x30), "5 plus 3, but only the low half: unlike SETCOL");

        call(0xF832, 0, 0, 0);
        assertEquals(0, colourAt(3, 10));
    }

    @Test
    void scanningTheKeyboardAndSavingRegisters() {
        call(0xF043, 0, 0, 0);
        assertEquals(0, machine.cpu().status() & 1, "carry with no key");
        machine.bus().keyboard().press(Key.A);
        call(0xF043, 0, 0, 0);
        assertEquals(1, machine.cpu().status() & 1, "carry with a key");
        assertEquals(0xC1, machine.cpu().a());
        machine.bus().keyboard().releaseAll();

        call(0xFF4A, 1, 2, 3);
        assertEquals(1, peek(0x07F0));
        assertEquals(2, peek(0x07F1));
        assertEquals(3, peek(0x07F2));
    }

    @Test
    void theMonitorCommands() {
        console.paste("CALL -159");

        console.paste("300:11 22 33 44");
        console.paste("304<300.30BM");
        assertEquals(0x44, peek(0x30B));
        assertTrue(console.paste("301").contains("0301- 22"), "one byte");

        assertFalse(console.paste("304<300.30BV").contains("("), "equal ranges verify quietly");
        machine.bus().write(0x305, 0x99);
        assertTrue(console.paste("304<300.30BV").contains("("), "a difference is shown");
        assertTrue(console.paste("300.303").contains("0300- 11 22 33 44"));
        assertTrue(console.paste("10+12").contains("=22"));
        assertTrue(console.paste("5-8").contains("=FD"));

        console.paste("320:A9 7 8D 40 3 60"); // LDA #7, STA $340, RTS
        assertTrue(console.paste("320L").contains("LDA"));
        console.paste("320G");
        assertEquals(7, peek(0x340));

        console.paste("I");
        assertEquals(0x7F, peek(0x32));
        console.paste("N");
        assertEquals(0, peek(0x32));
    }

    /* --- helpers for routines that wait for keys --------------------------- */

    /** Starts a JSR to the routine; it then loops where the returned address says. */
    private int start(int routine) {
        Program stub = Assembler.assemble("""
                .org $0300
                JSR %d
                STX $340
                STA $341
                done: JMP done
                """.formatted(routine));
        for (int i = 0; i < stub.code().length; i++) {
            machine.bus().write(stub.origin() + i, stub.code()[i] & 0xFF);
        }
        printed.setLength(0);
        machine.cpu().setPc(stub.origin());
        run(0.1); // until it listens: a key sent sooner is lost
        return stub.symbols().get("done");
    }

    /** Runs the machine, keys and all, collecting what is printed through COUT. */
    private void run(double seconds) {
        for (long i = 0, previous = 0; i < seconds * Mpf2Machine.CLOCK_HZ; i++) {
            machine.run(1);
            int pc = machine.cpu().pc();
            if (pc == 0xFDED && previous != pc) {
                printed.append((char) (machine.cpu().a() & 0x7F));
            }
            previous = pc;
        }
    }

    private void keys(String text) {
        PastedText.of(text).strokes().forEach(machine.typist()::type);
    }

    private void stroke(Key... keys) {
        machine.typist().type(Set.of(keys));
    }

    /**
     * Holds keys down for a moment. While listing, the ROM only glances at the
     * keyboard, too seldom for the typist to take its turn.
     */
    private void hold(Key... keys) {
        for (Key key : keys) {
            machine.bus().keyboard().press(key);
        }
        run(1);
        machine.bus().keyboard().releaseAll();
    }

    /** What GETLN and friends leave: X characters in page 2. */
    private String line() {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < peek(0x340); i++) {
            line.append((char) (peek(0x200 + i) & 0x7F));
        }
        return line.toString();
    }

    /** The eight bytes of a character cell, as hex. */
    private String cell(int column, int row) {
        byte[] bytes = new byte[8];
        for (int i = 0; i < 8; i++) {
            bytes[i] = (byte) peek(HiRes.rowAddress(0x2000, row * 8 + i) + column);
        }
        return HexFormat.of().formatHex(bytes);
    }

    private static final String BLANK = "0000000000000000";

    private void cursor(int column, int row) {
        machine.bus().write(0x24, column);
        machine.bus().write(0x25, row);
    }

    /* --- text --------------------------------------------------------------- */

    @Test
    void cout1PrintsKeepingTheRegistersAndHandlesReturnLineFeedAndBell() {
        call(0xFC58, 0, 0, 0);
        cursor(3, 5);
        call(0xFDF0, 0xC1, 17, 34);
        assertFalse(cell(3, 5).equals(BLANK), "nothing printed");
        assertEquals(0xC1, machine.cpu().a());
        assertEquals(17, machine.cpu().x());
        assertEquals(34, machine.cpu().y());
        assertEquals(4, peek(0x24));

        call(0xFDF0, 0x8D, 0, 0); // return
        assertEquals(0, peek(0x24));
        assertEquals(6, peek(0x25));
        cursor(7, 6);
        call(0xFDF0, 0x8A, 0, 0); // line feed
        assertEquals(7, peek(0x24));
        assertEquals(7, peek(0x25));
        call(0xFDF0, 0x87, 0, 0); // bell
        assertEquals(7, peek(0x24));
        assertEquals(7, peek(0x25));
    }

    @Test
    void crout1ClearsTheRestOfTheLineFirst() {
        call(0xFC58, 0, 0, 0);
        for (int column : new int[] {2, 10}) {
            cursor(column, 5);
            call(0xFDF0, 0xC1, 0, 0);
        }
        cursor(5, 5);
        call(0xFD8B, 0, 0, 0);

        assertFalse(cell(2, 5).equals(BLANK), "before the cursor");
        assertEquals(BLANK, cell(10, 5));
        assertEquals(0, peek(0x24));
        assertEquals(6, peek(0x25));
    }

    @Test
    void theBellRoutines() {
        call(0xFF3A, 0, 0, 0);
        assertEquals("\u0007", printed.toString());

        call(0xFBD9, 0x87, 0, 0);
        double seconds = (double) cycles / Mpf2Machine.CLOCK_HZ;
        assertTrue(seconds > 0.08 && seconds < 0.25, seconds + " s");
    }

    @Test
    void clrtopLeavesTheBottomEightRows() {
        call(0xF832, 0, 0, 0);
        call(0xF864, 5, 0, 0);
        call(0xF800, 39, 0, 3);
        call(0xF800, 40, 0, 3);
        call(0xF836, 0, 0, 0);

        assertEquals(0, colourAt(3, 39));
        assertEquals(5, colourAt(3, 40));
    }

    @Test
    void theTextWindow() {
        call(0xFC58, 0, 0, 0);
        int[] window = {5, 10, 2, 4};
        for (int i = 0; i < 4; i++) {
            machine.bus().write(0x20 + i, window[i]);
        }
        cursor(0, 2);
        call(0xFD8E, 0, 0, 0);
        for (int i = 0; i < 12; i++) {
            call(0xFDF0, 0xC1, 0, 0);
        }
        assertFalse(cell(5, 3).equals(BLANK), "starts at the left edge");
        assertEquals(BLANK, cell(4, 3));
        assertEquals(BLANK, cell(15, 3));
        assertEquals(BLANK, cell(5, 4), "nothing below the window");
    }

    /* --- input --------------------------------------------------------------- */

    @Test
    void rdkeyWaitsWithoutACursor() {
        call(0xFC58, 0, 0, 0);
        cursor(0, 5);
        int done = start(0xFD0C);
        int seed = peek(0x4E) | peek(0x4F) << 8;
        run(0.5);
        assertFalse(machine.cpu().pc() == done, "did not wait");
        assertEquals(BLANK, cell(0, 5), "a cursor, after all");
        assertFalse(seed == (peek(0x4E) | peek(0x4F) << 8), "$4E/$4F did not count");

        keys("Q");
        run(0.5);
        assertEquals(done, machine.cpu().pc());
        assertEquals('Q' + 128, peek(0x341));
    }

    @Test
    void getlnAndItsVariants() {
        machine.bus().write(0x33, '?' + 128);

        int done = start(0xFD6A);
        keys("HELLO\n");
        run(2);
        assertEquals(done, machine.cpu().pc());
        assertEquals("HELLO", line());
        assertTrue(printed.toString().startsWith("?HELLO"), printed.toString());

        start(0xFD67);
        keys("A\n");
        run(1);
        assertTrue(printed.toString().startsWith("\r?A"), printed.toString());
        assertEquals("A", line());

        start(0xFD6F);
        keys("B\n");
        run(1);
        assertTrue(printed.toString().startsWith("B"), printed.toString());
        assertEquals("B", line());
    }

    @Test
    void getlnShowsABlockAsTheCursor() {
        call(0xFC58, 0, 0, 0);
        cursor(0, 5);
        start(0xFD6F);
        run(0.5);

        assertEquals("7f".repeat(8), cell(0, 5));
    }

    @Test
    void editingALine() {
        start(0xFD6F);
        keys("ABC");
        stroke(Key.LEFT);
        keys("D\n");
        run(2);
        assertEquals("ABD", line(), "left arrow erases");

        call(0xFC58, 0, 0, 0);
        cursor(0, 5);
        start(0xFD6F);
        keys("XYZ");
        stroke(Key.LEFT);
        stroke(Key.LEFT);
        stroke(Key.RIGHT);
        stroke(Key.RIGHT);
        keys("\n");
        run(3);
        assertEquals("XYZ", line(), "right arrow takes what was there");

        int done = start(0xFD6F);
        keys("NO");
        stroke(Key.CONTROL, Key.X);
        keys("YES\n");
        run(3);
        assertEquals(done, machine.cpu().pc());
        assertEquals("YES", line(), "Ctrl-X abandons");
    }

    @Test
    void aLineHoldsUpTo255Characters() {
        int done = start(0xFD6F);
        keys("A".repeat(255) + "\n");
        run(40);
        assertEquals(done, machine.cpu().pc());
        assertEquals(255, peek(0x340));
    }

    @Test
    void theOutputAndInputVectors() {
        // Output to a routine that stores A.
        int[] out = {0x8D, 0x50, 0x03, 0x60};  // STA $350, RTS
        int[] in = {0xA9, 0xDA, 0x60};         // LDA #"Z", RTS
        for (int i = 0; i < out.length; i++) {
            machine.bus().write(0x360 + i, out[i]);
        }
        for (int i = 0; i < in.length; i++) {
            machine.bus().write(0x370 + i, in[i]);
        }
        assertEquals(0xFDF0, peek(0x36) | peek(0x37) << 8);
        machine.bus().write(0x36, 0x60);
        machine.bus().write(0x37, 0x03);
        call(0xFDED, 0xC1, 0, 0);
        assertEquals(0xC1, peek(0x350));

        machine.bus().write(0x38, 0x70);
        machine.bus().write(0x39, 0x03);
        int done = start(0xFD0C);
        run(0.1);
        assertEquals(done, machine.cpu().pc());
        assertEquals(0xDA, peek(0x341));
    }

    /* --- monitor commands ---------------------------------------------------- */

    private void fill(int value) {
        for (int i = 0x4000; i <= 0x40FF; i++) {
            machine.bus().write(i, value < 0 ? i & 0xFF : value);
        }
    }

    private byte[] range() {
        byte[] bytes = new byte[256];
        for (int i = 0; i < 256; i++) {
            bytes[i] = (byte) peek(0x4000 + i);
        }
        return bytes;
    }

    @Test
    void writingAndReadingTapeByName() {
        machine.insertTape(new FileTape(directory.resolve("monitor.tape")));
        console.paste("CALL -159");
        fill(-1);
        byte[] written = range();
        console.paste("4000.40FFW \"OTHER\"");
        fill(0x55);
        console.paste("4000.40FFW \"NAME\"");

        fill(0);
        console.paste("4000.40FFR \"OTHER\"");
        assertTrue(Arrays.equals(written, range()), "found by name, not the first read");
        console.paste("4000.40FFR \"NAME\"");
        assertEquals(0x55, peek(0x4080));
    }

    @Test
    void writingAndReadingTapeInTheAppleFormat() {
        FileTape tape = new FileTape(directory.resolve("apple.tape"));
        machine.insertTape(tape);
        console.paste("CALL -159");
        fill(-1);
        byte[] written = range();
        console.paste("4000.40FFWA");
        assertEquals(1, tape.blocks().size());
        assertEquals(256, tape.blocks().get(0).length, "the bytes alone, no header");

        fill(0);
        tape.rewind();
        console.paste("4000.40FFRA");
        assertTrue(Arrays.equals(written, range()));
    }

    @Test
    void controlCAndReturnGoBackToBasic() {
        console.paste("CALL -159");
        stroke(Key.CONTROL, Key.C);
        keys("\n");
        run(2);
        assertTrue(console.paste("PRINT 6*7").contains("42"));
    }

    @Test
    void controlSPausesAListingAndControlQContinuesIt() {
        StringBuilder program = new StringBuilder();
        for (int line = 1; line <= 60; line++) {
            program.append(line).append(" REM\n");
        }
        console.paste(program.toString());
        printed.setLength(0);
        keys("LIST\n");
        run(0.5);
        hold(Key.CONTROL, Key.S);
        run(2);
        int paused = printed.length();
        run(5);
        assertEquals(paused, printed.length(), "did not pause");
        assertFalse(printed.toString().contains("60  REM"), "listed it all before the pause");

        hold(Key.CONTROL, Key.Q);
        run(30);
        assertTrue(printed.toString().contains("60  REM"), "did not continue: " + printed);
    }
}
