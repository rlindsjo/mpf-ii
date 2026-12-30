package net.tilialacus.mpf2.core;

import java.io.IOException;

/** {@code examples/c/breakout_text.c} has to play like the assembly it was ported from. */
class BreakoutTextCTest extends BreakoutTextAssemblyTest {

    @Override
    AssemblyGame load() throws IOException {
        return AssemblyGame.compiled("breakout_text");
    }
}
