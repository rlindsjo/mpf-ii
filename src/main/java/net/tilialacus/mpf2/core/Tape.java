package net.tilialacus.mpf2.core;

import java.util.Optional;

/** A digital tape: a sequence of blocks, as the ROM's tape routines see it. */
public interface Tape {

    /** Adds a block at the end of the tape. */
    void write(byte[] block);

    /** The next block, or empty at the end of the tape. */
    Optional<byte[]> read();

    /** Makes the next read start from the first block. */
    void rewind();
}
