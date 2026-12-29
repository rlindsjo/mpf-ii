package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TapeContents;
import net.tilialacus.mpf2.core.TapeContents.Place;
import net.tilialacus.mpf2.core.TapeMaker;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TapeLoaderTest {

    /** INC $0300 or $0301, then loop. */
    private static byte[] marker(int low) {
        return new byte[] {(byte) 0xEE, (byte) low, 0x03, 0x4C, 0x03, 0x40};
    }

    @TempDir
    Path directory;

    private Mpf2Machine machine;
    private FileTape tape;
    private List<Place> entries;

    private void start() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        tape = new FileTape(directory.resolve("t.tape"));
        // Two programs with one name, then the same again as raw memory.
        TapeMaker.runnable(rom.get(), "SAME", 0x4000, marker(0)).forEach(tape::write);
        TapeMaker.runnable(rom.get(), "SAME", 0x4000, marker(1)).forEach(tape::write);
        TapeMaker.binary("RAW", 0x4000, marker(2)).forEach(tape::write);
        entries = TapeContents.places(tape.blocks());
        machine = new Mpf2Machine(rom.get());
        machine.insertTape(tape);
        run(2);
    }

    private void run(int seconds) {
        machine.run((long) seconds * Mpf2Machine.CLOCK_HZ);
    }

    private void loadAndWait(int entry, boolean run) {
        machine.reset();
        TapeLoader.load(machine, tape, entries.get(entry), run);
        while (machine.typist().busy()) {
            run(1);
        }
        run(2);
    }

    private int[] counts() {
        return new int[] {machine.bus().read(0x300), machine.bus().read(0x301), machine.bus().read(0x302)};
    }

    private void clearCounts() {
        for (int i = 0x300; i <= 0x302; i++) {
            machine.bus().write(i, 0);
        }
    }

    @Test
    void runsTheChosenEntryEvenWhenNamesRepeatAndWhileSomethingElseRuns() {
        start();
        clearCounts();

        loadAndWait(1, true);
        assertArrayEquals(new int[] {0, 1, 0}, counts());

        loadAndWait(0, true); // the second program is still looping
        assertArrayEquals(new int[] {1, 1, 0}, counts());

        loadAndWait(2, true);
        assertArrayEquals(new int[] {1, 1, 1}, counts());
    }

    @Test
    void canLoadWithoutRunning() {
        start();
        clearCounts();

        loadAndWait(2, false);

        assertEquals(0xEE, machine.bus().read(0x4000));
        assertArrayEquals(new int[] {0, 0, 0}, counts());
    }
}
