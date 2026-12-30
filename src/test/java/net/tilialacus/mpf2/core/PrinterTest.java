package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

/** What the ROM sends to the printer, and what ends up on the paper. */
class PrinterTest {

    private BasicConsole console;
    private PrinterPaper paper;

    private void boot() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        console = new BasicConsole(rom.get());
        paper = new PrinterPaper(rom.get());
        console.machine.connectPrinter(paper::accept);
    }

    @Test
    void hardCopyPrintsTheWholeScreenAsDotsAndReadsItAsText() {
        boot();
        console.paste("HOME:PRINT \"A@ 9?\":INVERSE:PRINT \"INV\":NORMAL:PRINT CHR$(242);CHR$(229)");
        console.paste("HC");

        String[] rows = paper.takeText().split("\n", -1);
        assertEquals("A@ 9?", rows[0]);
        assertEquals("INV", rows[1].stripTrailing().substring(0, 3));
        assertEquals("?", rows[2], "a graphic character is not text");
        assertEquals(192, paper.takeDotLines().size());
    }

    @Test
    void printOnCopiesEachLineAsItIsPrinted() {
        boot();
        console.paste("10 PRTON\n20 PRINT \"HI \";6*7\n30 PRINT \"BYE\"\n40 PRTOFF\nRUN");

        String text = paper.takeText();
        assertTrue(text.contains("HI 42\nBYE\n"), text);
    }

    @Test
    void whatIsTypedAfterPrintingArrivesWhole() {
        boot();
        console.paste("10 PRTON\n20 PRINT 2\n30 PRTOFF\nRUN");

        assertTrue(console.paste("PRINT 6*7").contains("42"), "the first key was lost");
    }

    @Test
    void charactersSentByAProgramArriveAsTheyAre() {
        boot();
        // For each: the byte to $C000, then the strobe high, low and high again.
        for (char c : "OK\r".toCharArray()) {
            Bus bus = console.machine.bus();
            bus.write(0xC059, 0);
            bus.write(0xC000, c | 0x80);
            bus.write(0xC058, 0);
            bus.write(0xC059, 0);
        }

        assertEquals("OK\n", paper.takeText());
        assertEquals(0, paper.takeDotLines().size());
    }

    @Test
    void scanningTheKeyboardPrintsNothing() {
        boot();
        console.paste("10 PRINT 1\nRUN");

        assertEquals("", paper.takeText());
    }
}
