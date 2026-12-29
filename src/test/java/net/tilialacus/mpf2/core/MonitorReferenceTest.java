package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Holds {@code docs/monitor.md} to the ROM: its routines and commands. Skipped without it. */
class MonitorReferenceTest {

    private BasicConsole console;
    private Mpf2Machine machine;
    private final StringBuilder printed = new StringBuilder();
    private long cycles;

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
}
