package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;

/** An assembly program from the project, started from the monitor as a user would. */
final class AssemblyGame {

    final Mpf2Machine machine;
    private final Program program;

    private AssemblyGame(Mpf2Machine machine, Program program) {
        this.machine = machine;
        this.program = program;
    }

    /** Skips the calling test if there is no ROM. */
    static AssemblyGame load(String source) throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        Mpf2Machine machine = new Mpf2Machine(rom.get());
        Program program = Assembler.assemble(Files.readString(Path.of(source)));
        AssemblyGame game = new AssemblyGame(machine, program);
        game.run(2);
        for (int i = 0; i < program.code().length; i++) {
            machine.bus().write(program.origin() + i, program.code()[i] & 0xFF);
        }
        String go = "CALL -159\n%04XG\n".formatted(program.origin());
        PastedText.of(go).strokes().forEach(machine.typist()::type);
        for (int i = 0; i < 1000 && machine.cpu().pc() >>> 8 != program.origin() >>> 8; i++) {
            machine.run(1000);
        }
        return game;
    }

    void run(double seconds) {
        machine.run((long) (seconds * Mpf2Machine.CLOCK_HZ));
    }

    int address(String name) {
        return program.symbols().get(name);
    }

    int peek(String name) {
        return machine.bus().read(address(name));
    }

    /** Straight onto the matrix: the typist paces keys for a human, too slowly for a test player. */
    void hold(Key key) {
        machine.bus().keyboard().releaseAll();
        if (key != null) {
            machine.bus().keyboard().press(key);
        }
    }
}
