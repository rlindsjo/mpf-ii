package net.tilialacus.mpf2.core;

final class FlatMemory implements Bus {

    private final byte[] bytes = new byte[0x10000];

    @Override
    public int read(int address) {
        return bytes[address & 0xFFFF] & 0xFF;
    }

    @Override
    public void write(int address, int value) {
        bytes[address & 0xFFFF] = (byte) value;
    }
}
