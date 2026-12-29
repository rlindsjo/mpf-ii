package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.util.Optional;

import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;

class TapeMenuTest {

    @Test
    void theChooserStartsWhereTheEmulatorWasStarted() {
        assertEquals(new File("/work/mpf", "programs.tape"), TapeMenu.suggestion(null, "/work/mpf"));
    }

    @Test
    void aTapeGivenAtStartIsShownAsInserted() throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        TapeMenu menu = new TapeMenu(null, new Mpf2Machine(rom.get()), () -> { });

        menu.insert(new File("worm.tape"));

        assertEquals("Tape: worm.tape", menu.getText());
    }

    @Test
    void thenAtTheTapeUsedLast() {
        File last = new File("/tapes/games.tape");

        assertEquals(last, TapeMenu.suggestion(last, "/work/mpf"));
    }
}
