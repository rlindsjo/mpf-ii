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

/**
 * Writes {@code tapes/games.tape}: every example, ready to {@code LOADT} and
 * {@code RUN}. The C examples are included if {@code cPrograms} has built them.
 */
public final class ExamplesTape {

    private static final Path TAPE = Path.of("tapes/games.tape");
    private static final Path EXAMPLES = Path.of("examples");
    static final Path COMPILED = Path.of("build/cc65/examples");
    /** Where cc65/mpf2.cfg puts a C program. */
    private static final int C_START = 0x4000;

    private ExamplesTape() {
    }

    public static void main(String[] args) throws IOException {
        SystemRom rom = SystemRom.fromClasspath()
                .orElseThrow(() -> new IllegalStateException("The tape needs the ROM, which this build lacks"));
        List<byte[]> blocks = blocks(rom, COMPILED);
        Files.createDirectories(TAPE.getParent());
        Files.deleteIfExists(TAPE);
        FileTape tape = new FileTape(TAPE);
        blocks.forEach(tape::write);
        System.out.println("Wrote " + TAPE);
    }

    static List<byte[]> blocks(SystemRom rom, Path compiled) throws IOException {
        List<byte[]> blocks = new ArrayList<>();
        blocks.addAll(TapeMaker.basic(rom, "BREAK", read("breakout.bas")));
        blocks.addAll(assembled(rom, "BRKTXT", "breakout_text.asm"));
        blocks.addAll(assembled(rom, "BRKOUT", "breakout.asm"));
        blocks.addAll(assembled(rom, "WORM", "worm.asm"));
        blocks.addAll(assembled(rom, "MOTHS", "moths.asm"));
        blocks.addAll(assembled(rom, "MOLE", "gemmole.asm"));
        blocks.addAll(compiled(rom, "HELLO", compiled.resolve("hello.bin")));
        blocks.addAll(compiled(rom, "CBRKT", compiled.resolve("breakout_text.bin")));
        blocks.addAll(compiled(rom, "CBRKO", compiled.resolve("breakout.bin")));
        blocks.addAll(compiled(rom, "CWORM", compiled.resolve("worm.bin")));
        return blocks;
    }

    private static List<byte[]> assembled(SystemRom rom, String name, String file) throws IOException {
        Program program = Assembler.assemble(read(file));
        return TapeMaker.runnable(rom, name, program.origin(), program.code());
    }

    private static List<byte[]> compiled(SystemRom rom, String name, Path binary) throws IOException {
        if (!Files.exists(binary)) {
            System.out.println("Leaving out " + name + ": " + binary + " has not been built");
            return List.of();
        }
        return TapeMaker.runnable(rom, name, C_START, Files.readAllBytes(binary));
    }

    private static String read(String file) throws IOException {
        return Files.readString(EXAMPLES.resolve(file), StandardCharsets.UTF_8);
    }
}
