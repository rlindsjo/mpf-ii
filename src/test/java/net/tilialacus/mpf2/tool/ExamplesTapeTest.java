package net.tilialacus.mpf2.tool;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;

class ExamplesTapeTest {

    @Test
    void theTapeInTheRepositoryMatchesTheExamples() throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");

        List<byte[]> expected = ExamplesTape.blocks(rom.get());

        assertArrayEquals(expected.toArray(byte[][]::new),
                new FileTape(ExamplesTape.TAPE).blocks().toArray(byte[][]::new),
                "rebuild it with: ./gradlew examplesTape");
    }
}
