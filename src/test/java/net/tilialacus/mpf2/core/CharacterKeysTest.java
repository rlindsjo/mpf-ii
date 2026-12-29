package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

class CharacterKeysTest {

    private static final String TYPABLE =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789 !\"#$%&'()*+,-./:;<=>?@^";

    @Test
    void lowerCaseUsesTheSameKey() {
        assertEquals(CharacterKeys.of('A'), CharacterKeys.of('a'));
    }

    @Test
    void symbolsCanNeedShift() {
        assertEquals(Optional.of(Set.of(Key.SHIFT, Key.DIGIT_2)), CharacterKeys.of('"'));
    }

    @Test
    void someCharactersCannotBeTyped() {
        assertTrue(CharacterKeys.of('[').isEmpty());
        assertTrue(CharacterKeys.of('\n').isEmpty());
    }

    @Test
    void theRomReadsBackEveryCharacter() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");

        StringBuilder read = new StringBuilder();
        for (char c : TYPABLE.toCharArray()) {
            Mpf2Machine machine = new Mpf2Machine(rom.get());
            machine.run(2L * Mpf2Machine.CLOCK_HZ);
            CharacterKeys.of(c).orElseThrow().forEach(machine.bus().keyboard()::press);
            machine.run(Mpf2Machine.CLOCK_HZ / 20);
            // The ROM collects the line at $0200, with the high bit set or clear.
            read.append((char) (machine.bus().read(0x0200) & 0x7F));
        }

        assertEquals(TYPABLE, read.toString());
    }
}
