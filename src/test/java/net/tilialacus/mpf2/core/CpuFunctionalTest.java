package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.InputStream;

import org.junit.jupiter.api.Test;

/**
 * Runs Klaus Dormann's functional test, which covers every documented opcode
 * including decimal mode. It traps by jumping to itself: at the success address
 * when everything passed, anywhere else at the failing check. Skipped when the
 * binary is not in {@code src/test/resources}.
 */
class CpuFunctionalTest {

    private static final int START = 0x0400;
    private static final int SUCCESS = 0x3469;

    @Test
    void passesTheFunctionalTest() throws IOException {
        FlatMemory memory = new FlatMemory();
        try (InputStream in = getClass().getResourceAsStream("/6502_functional_test.bin")) {
            assumeTrue(in != null, "6502_functional_test.bin is not available");
            byte[] image = in.readAllBytes();
            for (int i = 0; i < image.length; i++) {
                memory.write(i, image[i]);
            }
        }
        Cpu6502 cpu = new Cpu6502(memory);
        cpu.setPc(START);

        int previous;
        long instructions = 0;
        do {
            previous = cpu.pc();
            cpu.step();
        } while (cpu.pc() != previous && ++instructions < 100_000_000L);

        assertEquals("$%04X".formatted(SUCCESS), "$%04X".formatted(cpu.pc()));
    }
}
