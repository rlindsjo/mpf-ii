package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

/** Pastes programs into the real ROM; skipped without it. */
class PasteSessionTest {

    @Test
    void aProgramThatScrollsTheScreenArrivesWhole() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        Mpf2Machine machine = new Mpf2Machine(rom.get());
        machine.run(2L * Mpf2Machine.CLOCK_HZ);

        // Every line adds its number, so a lost or garbled one shows in the sum.
        StringBuilder program = new StringBuilder("1 S = 0\n");
        int expected = 0;
        for (int line = 10; line < 50; line++) {
            program.append(line).append(" S = S + ").append(line).append(" : REM \"PADDING\"\n");
            expected += line;
        }
        program.append("60 POKE 768,S / 256 : POKE 769,S - INT(S / 256) * 256\nLIST\nRUN");

        PastedText.of(program.toString()).strokes().forEach(machine.typist()::type);
        while (machine.typist().busy()) {
            machine.run(Mpf2Machine.CLOCK_HZ);
        }
        machine.run(10L * Mpf2Machine.CLOCK_HZ); // RUN

        assertEquals(expected, machine.bus().read(768) * 256 + machine.bus().read(769));
    }
}
