package net.tilialacus.mpf2.tool;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TapeMaker;

/** Writes {@code examples/games.tape}: every example game, ready to {@code LOADT} and {@code RUN}. */
public final class ExamplesTape {

    static final Path TAPE = Path.of("examples/games.tape");

    private ExamplesTape() {
    }

    public static void main(String[] args) throws IOException {
        SystemRom rom = SystemRom.fromClasspath()
                .orElseThrow(() -> new IllegalStateException("The tape needs the ROM, which this build lacks"));
        List<byte[]> blocks = blocks(rom);
        Files.deleteIfExists(TAPE);
        FileTape tape = new FileTape(TAPE);
        blocks.forEach(tape::write);
        System.out.println("Wrote " + TAPE);
    }

    static List<byte[]> blocks(SystemRom rom) throws IOException {
        List<byte[]> blocks = new ArrayList<>();
        blocks.addAll(TapeMaker.basic(rom, "BREAK", read("breakout.bas")));
        blocks.addAll(assembled(rom, "BRKTXT", "breakout_text.asm"));
        blocks.addAll(assembled(rom, "BRKOUT", "breakout.asm"));
        blocks.addAll(assembled(rom, "WORM", "worm.asm"));
        return blocks;
    }

    private static List<byte[]> assembled(SystemRom rom, String name, String file) throws IOException {
        Program program = Assembler.assemble(read(file));
        return TapeMaker.runnable(rom, name, program.origin(), program.code());
    }

    private static String read(String file) throws IOException {
        return Files.readString(TAPE.resolveSibling(file), StandardCharsets.UTF_8);
    }
}
