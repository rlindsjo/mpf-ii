package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SystemRomTest {

    @Test
    void rejectsImagesOfTheWrongSize() {
        assertThrows(IllegalArgumentException.class, () -> new SystemRom(new byte[0x3000]));
    }

    @Test
    void missingResourceGivesNoRom() {
        assertTrue(SystemRom.fromResource("/roms/no-such.rom").isEmpty());
    }
}
