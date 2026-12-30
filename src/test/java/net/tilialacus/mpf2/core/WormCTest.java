package net.tilialacus.mpf2.core;

import java.io.IOException;

/** {@code examples/c/worm.c} has to play like the assembly it was ported from. */
class WormCTest extends WormAssemblyTest {

    @Override
    AssemblyGame load() throws IOException {
        return AssemblyGame.compiled("worm");
    }

    @Override
    int at(int x, int y) {
        return address("grid") + y * 40 + x;
    }
}
