package net.tilialacus.mpf2.core;

import java.io.IOException;

/** {@code examples/c/breakout.c} has to play like the assembly it was ported from. */
class BreakoutCTest extends BreakoutAssemblyTest {

    @Override
    AssemblyGame load() throws IOException {
        return AssemblyGame.compiled("breakout");
    }

    /** The same player takes longer to line up the last bricks here. */
    @Override
    int patience() {
        return 60_000;
    }
}
