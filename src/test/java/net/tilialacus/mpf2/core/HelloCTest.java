package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;

import org.junit.jupiter.api.Test;

/** stdio through the ROM, and BASIC after a C program has used its zero page. */
class HelloCTest {

    private static final int CHARACTER_OUT = 0xFDED;
    private static final int SCREEN_OUT = 0xFDF0;

    private final StringBuilder output = new StringBuilder();
    private AssemblyGame game;

    /** Types the text and collects what the ROM is asked to print meanwhile. */
    private String type(String text) {
        output.setLength(0);
        PastedText.of(text).strokes().forEach(game.machine.typist()::type);
        int previous = 0;
        for (int i = 0; i < 6 * Mpf2Machine.CLOCK_HZ; i++) {
            game.machine.run(1);
            int pc = game.machine.cpu().pc();
            // A program calls $FDED, which jumps through to $FDF0; count either once.
            if (pc != previous && (pc == CHARACTER_OUT || pc == SCREEN_OUT && previous < 0xC000)) {
                output.append((char) (game.machine.cpu().a() & 0x7F));
            }
            previous = pc;
        }
        return output.toString().replace('\r', '\n');
    }

    @Test
    void readsALineAndPrintsFoldedToUpperCaseThenResetGivesBasicBack() throws IOException {
        game = AssemblyGame.compiled("hello");
        game.run(1);

        String said = type("ADA\n");
        assertTrue(said.contains("HELLO, ADA! 6 TIMES 7 IS 42."), said);

        game.machine.reset();
        game.run(1);
        String basic = type("10 A$=\"OK\"\n20 FOR I=1 TO 3:PRINT A$;I*7;:NEXT\nRUN\n");
        assertTrue(basic.contains("OK7OK14OK21"), basic);
    }
}
