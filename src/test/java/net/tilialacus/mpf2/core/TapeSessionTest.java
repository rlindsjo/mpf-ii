package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** SAVE and LOAD typed at the real ROM; skipped without it. */
class TapeSessionTest {

    @TempDir
    Path directory;

    private int source;

    private Mpf2Machine boot(Tape tape) {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        Mpf2Machine machine = new Mpf2Machine(rom.get());
        machine.insertTape(tape);
        machine.run(2L * Mpf2Machine.CLOCK_HZ);
        return machine;
    }

    private void type(Mpf2Machine machine, String text) {
        for (char c : text.toCharArray()) {
            Set<Key> keys = c == '\n' ? Set.of(Key.RETURN) : CharacterKeys.of(c).orElseThrow();
            machine.typist().press(++source, keys);
            machine.typist().release(source);
        }
        // Time for the keys to go in, then for the command to finish.
        machine.run((6L + text.length() / 8) * Mpf2Machine.CLOCK_HZ);
    }

    @Test
    void loadTFindsAProgramByName() {
        FileTape tape = new FileTape(directory.resolve("programs.tape"));
        Mpf2Machine saving = boot(tape);
        type(saving, "10 POKE 768,11\nSAVE T \"FIRST\"\n");
        type(saving, "NEW\n10 POKE 768,22\nSAVE T \"INFERN\"\n");

        // Ask for the second, then for the first, which lies behind.
        assertEquals(22, loadAndRun(tape, "LOAD T \"INFERN\"\n"));
        assertEquals(11, loadAndRun(tape, "LOAD T \"FIRST\"\n"));
    }

    @Test
    void aProgramLongerThanOneRecordSurvives() {
        FileTape tape = new FileTape(directory.resolve("long.tape"));
        Mpf2Machine saving = boot(tape);
        StringBuilder program = new StringBuilder();
        for (int line = 1; line <= 20; line++) {
            program.append(line).append(" REM ABCDEFGHIJKLMNOPQRSTUVWXYZ\n");
        }
        program.append("30 POKE 768,33\n");
        type(saving, program.toString());
        type(saving, "SAVE T \"LONG\"\n");

        assertEquals(33, loadAndRun(tape, "LOAD T \"LONG\"\n"));
    }

    @Test
    void saveAAndLoadAWorkToo() {
        FileTape tape = new FileTape(directory.resolve("plain.tape"));
        type(boot(tape), "10 POKE 768,44\nSAVE A\n");
        tape.rewind();

        assertEquals(44, loadAndRun(tape, "LOAD A\n"));
    }

    @Test
    void contentsListWhatTheRomSaved() {
        FileTape tape = new FileTape(directory.resolve("listed.tape"));
        Mpf2Machine machine = boot(tape);
        type(machine, "10 END\nSAVE T \"HELLO\"\nSAVE A\n");

        List<TapeContents.Entry> entries = TapeContents.of(tape.blocks());

        assertEquals(2, entries.size(), entries::toString);
        assertEquals("HELLO", entries.get(0).name());
        assertEquals(TapeContents.Kind.APPLE_BASIC, entries.get(1).kind());
        assertEquals(entries.get(0).bytes(), entries.get(1).bytes());
    }

    private int loadAndRun(Tape tape, String load) {
        Mpf2Machine fresh = boot(tape);
        type(fresh, load);
        type(fresh, "RUN\n");
        return fresh.bus().read(768);
    }
}
