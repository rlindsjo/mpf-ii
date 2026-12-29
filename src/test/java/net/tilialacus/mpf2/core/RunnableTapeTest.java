package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RunnableTapeTest {

    @TempDir
    Path directory;

    private SystemRom rom;
    private Mpf2Machine machine;

    @BeforeEach
    void findRom() {
        Optional<SystemRom> found = SystemRom.fromClasspath();
        assumeTrue(found.isPresent(), "system ROM is not available");
        rom = found.get();
    }

    private void load(List<byte[]> blocks) {
        FileTape tape = new FileTape(directory.resolve("t.tape"));
        blocks.forEach(tape::write);
        tape.rewind();
        machine = new Mpf2Machine(rom);
        machine.insertTape(tape);
        run(2);
        type("LOADT \"GAME\"\n");
    }

    private void type(String text) {
        PastedText.of(text).strokes().forEach(machine.typist()::type);
        while (machine.typist().busy()) {
            run(1);
        }
        run(2);
    }

    private void run(int seconds) {
        machine.run((long) seconds * Mpf2Machine.CLOCK_HZ);
    }

    private byte[] memory(int from, int length) {
        byte[] bytes = new byte[length];
        for (int i = 0; i < length; i++) {
            bytes[i] = (byte) machine.bus().read(from + i);
        }
        return bytes;
    }

    /** Code that counts its starts at $300, padded to the wanted length. */
    @ParameterizedTest
    @ValueSource(ints = {4, 255, 256, 512, 1000})
    void loadRunAndRunAgain(int length) {
        byte[] code = new byte[length];
        for (int i = 0; i < length; i++) {
            code[i] = (byte) (i * 7 + 1);
        }
        // INC $0300, RTS
        System.arraycopy(new byte[] {(byte) 0xEE, 0x00, 0x03, 0x60}, 0, code, 0, 4);
        load(TapeMaker.runnable(rom, "game", 0x4000, code));

        type("RUN\n");

        assertEquals(1, machine.bus().read(0x300));
        assertArrayEquals(code, memory(0x4000, length));
        assertEquals(0, machine.bus().read(0x4000 + length), "copied too much");

        machine.bus().write(0x4000 + length - 1, 0);
        type("RUN\n");

        assertEquals(2, machine.bus().read(0x300));
        assertArrayEquals(code, memory(0x4000, length));
    }

    @ParameterizedTest
    @ValueSource(strings = {"breakout", "breakout_text"})
    void theGamesStart(String name) throws IOException {
        Program program = Assembler.assemble(Files.readString(Path.of("examples/" + name + ".asm")));
        load(TapeMaker.runnable(rom, "game", program.origin(), program.code()));

        PastedText.of("RUN\n").strokes().forEach(machine.typist()::type);

        // Nobody plays, so balls are soon lost: look for the three lives it starts with.
        int lives = program.symbols().get("lives");
        for (int i = 0; i < 100 && machine.bus().read(lives) != 3; i++) {
            machine.run(Mpf2Machine.CLOCK_HZ / 20);
        }
        assertEquals(3, machine.bus().read(lives));
    }

    @Test
    void refusesWhatCannotBeLoadedThatWay() {
        assertThrows(IllegalArgumentException.class,
                () -> TapeMaker.runnable(rom, "game", 0x0810, new byte[100]));
        assertThrows(IllegalArgumentException.class,
                () -> TapeMaker.runnable(rom, "game", 0x4000, new byte[0x1900]));
    }
}
