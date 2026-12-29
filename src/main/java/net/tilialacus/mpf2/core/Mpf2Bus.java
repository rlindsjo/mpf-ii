package net.tilialacus.mpf2.core;

/** The MPF-II memory map. */
public final class Mpf2Bus implements Bus {

    private static final int IO_START = 0xC000;

    private final byte[] ram = new byte[0x10000];

    @Override
    public int read(int address) {
        int a = address & 0xFFFF;
        return a < IO_START ? ram[a] & 0xFF : 0;
    }

    @Override
    public void write(int address, int value) {
        int a = address & 0xFFFF;
        if (a < IO_START) {
            ram[a] = (byte) value;
        }
    }
}
