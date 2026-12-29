package net.tilialacus.mpf2.core;

/** The CPU's view of the 64 KB address space. */
public interface Bus {

    /** Reads the byte at a 16-bit address, returned as 0..255. */
    int read(int address);

    /** Writes the low 8 bits of {@code value} to a 16-bit address. */
    void write(int address, int value);
}
