package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;

/** A machine code program from the project, started from the monitor as a user would. */
final class AssemblyGame {

    final Mpf2Machine machine;
    private final Map<String, Integer> symbols;
    /** Assembly keeps the score in decimal digits, C as a number. */
    private final boolean decimalScore;

    private AssemblyGame(Mpf2Machine machine, Map<String, Integer> symbols, boolean decimalScore) {
        this.machine = machine;
        this.symbols = symbols;
        this.decimalScore = decimalScore;
    }

    /** Assembles the source. Skips the calling test if there is no ROM. */
    static AssemblyGame load(String source) throws IOException {
        Program program = Assembler.assemble(Files.readString(Path.of(source)));
        return start(program.origin(), program.code(), program.symbols(), true);
    }

    /** A C example as the build left it. Skips the calling test if cc65 did not build it. */
    static AssemblyGame compiled(String name) throws IOException {
        Path folder = Path.of("build/cc65/examples");
        Path binary = folder.resolve(name + ".bin");
        assumeTrue(Files.exists(binary), "cc65 is not available");
        Map<String, Integer> symbols = new HashMap<>();
        // Lines such as "al 004012 ._score"; C names get a leading underscore.
        for (String line : Files.readAllLines(folder.resolve(name + ".lbl"))) {
            String[] part = line.split(" ");
            if (part[2].startsWith("._")) {
                symbols.put(part[2].substring(2), Integer.parseInt(part[1], 16));
            }
        }
        return start(0x4000, Files.readAllBytes(binary), symbols, false);
    }

    private static AssemblyGame start(int origin, byte[] code, Map<String, Integer> symbols, boolean decimalScore) {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        Mpf2Machine machine = new Mpf2Machine(rom.get());
        AssemblyGame game = new AssemblyGame(machine, symbols, decimalScore);
        game.run(2);
        for (int i = 0; i < code.length; i++) {
            machine.bus().write(origin + i, code[i] & 0xFF);
        }
        String go = "CALL -159\n%04XG\n".formatted(origin);
        PastedText.of(go).strokes().forEach(machine.typist()::type);
        for (int i = 0; i < 1000 && machine.cpu().pc() >>> 8 != origin >>> 8; i++) {
            machine.run(1000);
        }
        return game;
    }

    /** Whether the speaker makes any sound while the machine runs this long. */
    boolean heard(double seconds) {
        machine.connectSpeaker(new Speaker(8000));
        run(seconds);
        for (short sample : machine.sound()) {
            if (sample != 0) {
                return true;
            }
        }
        return false;
    }

    void run(double seconds) {
        machine.run((long) (seconds * Mpf2Machine.CLOCK_HZ));
    }

    int address(String name) {
        return symbols.get(name);
    }

    int peek(String name) {
        return machine.bus().read(address(name));
    }

    int score() {
        int low = peek("score");
        int high = machine.bus().read(address("score") + 1);
        return decimalScore ? Integer.parseInt("%02X%02X".formatted(high, low)) : high << 8 | low;
    }

    /** Straight onto the matrix: the typist paces keys for a human, too slowly for a test player. */
    void hold(Key key) {
        machine.bus().keyboard().releaseAll();
        if (key != null) {
            machine.bus().keyboard().press(key);
        }
    }
}
