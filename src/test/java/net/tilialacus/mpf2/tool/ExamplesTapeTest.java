package net.tilialacus.mpf2.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TapeContents;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExamplesTapeTest {

    @TempDir
    Path folder;

    private List<String> names(Path compiled) throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        FileTape tape = new FileTape(folder.resolve("games.tape"));
        ExamplesTape.blocks(rom.get(), compiled).forEach(tape::write);
        return TapeContents.of(tape.blocks()).stream().map(entry -> entry.name()).toList();
    }

    @Test
    void holdsBasicAndAssemblyExamplesWithoutCc65() throws IOException {
        assertEquals(List.of("BREAK", "BRKTXT", "BRKOUT", "WORM", "MOTHS", "MOLE"), names(folder));
    }

    @Test
    void holdsTheCExamplesOnceTheyAreBuilt() throws IOException {
        assumeTrue(Files.exists(ExamplesTape.COMPILED.resolve("worm.bin")), "cc65 is not available");

        assertEquals(List.of("BREAK", "BRKTXT", "BRKOUT", "WORM", "MOTHS", "MOLE", "HELLO", "CBRKT", "CBRKO", "CWORM"),
                names(ExamplesTape.COMPILED));
    }
}
