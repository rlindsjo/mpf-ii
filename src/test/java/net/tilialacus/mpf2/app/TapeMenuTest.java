package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.File;

import org.junit.jupiter.api.Test;

class TapeMenuTest {

    @Test
    void theChooserStartsWhereTheEmulatorWasStarted() {
        assertEquals(new File("/work/mpf", "programs.tape"), TapeMenu.suggestion(null, "/work/mpf"));
    }

    @Test
    void thenAtTheTapeUsedLast() {
        File last = new File("/tapes/games.tape");

        assertEquals(last, TapeMenu.suggestion(last, "/work/mpf"));
    }
}
