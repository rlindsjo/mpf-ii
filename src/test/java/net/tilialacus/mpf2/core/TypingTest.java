package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** Types at the real ROM through the whole input path; skipped without it. */
class TypingTest {

    private Mpf2Machine machine;
    private int source;

    private void boot() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        machine = new Mpf2Machine(rom.get());
        seconds(2);
    }

    private void seconds(int seconds) {
        machine.run((long) seconds * Mpf2Machine.CLOCK_HZ);
    }

    private void tap(Set<Key> keys) {
        machine.typist().press(++source, keys);
        machine.typist().release(source);
    }

    private void type(String text) {
        for (char c : text.toCharArray()) {
            tap(c == '\n' ? Set.of(Key.RETURN) : CharacterKeys.of(c).orElseThrow());
        }
        seconds(1);
    }

    private String line(int length) {
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < length; i++) {
            text.append((char) (machine.bus().read(0x0200 + i) & 0x7F));
        }
        return text.toString();
    }

    @Test
    void keystrokesQueuedAtOnceAllArrive() {
        boot();

        type("AABBA \"11\"");

        assertEquals("AABBA \"11\"", line(10));
    }

    @Test
    void nothingIsLostWhileTheRomHandlesALine() {
        boot();

        type("10 REM\nFOO\nLIST\nABC");
        seconds(3);

        assertEquals("ABC", line(3));
    }

    @Test
    void leftArrowDeletesACharacter() {
        boot();

        type("AB");
        tap(Set.of(Key.LEFT));
        type("C");

        assertEquals("AC", line(2));
    }

    @Test
    void shiftAndCtrlTypeAWholeKeyword() {
        boot();

        tap(Set.of(Key.SHIFT, Key.CONTROL, Key.SLASH)); // POKE
        type("768,9\n");

        assertEquals(9, machine.bus().read(768));
    }

    @Test
    void ctrlCStopsARunningProgram() {
        boot();
        type("10 GOTO 10\nRUN\n");
        type("XY");
        String whileRunning = line(2);

        tap(Set.of(Key.CONTROL, Key.C));
        seconds(1);
        type("XY");

        assertEquals("XY", line(2));
        assertEquals(false, "XY".equals(whileRunning));
    }
}
