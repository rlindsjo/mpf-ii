package net.tilialacus.mpf2.core;

/** Synthetic ROM images, so tests never depend on the copyrighted one. */
final class TestRoms {

    private TestRoms() {
    }

    /** Each byte holds the high byte of its address XOR the low byte. */
    static SystemRom patterned() {
        byte[] image = new byte[SystemRom.SIZE];
        for (int i = 0; i < image.length; i++) {
            image[i] = (byte) (valueAt(0xC000 + i));
        }
        return new SystemRom(image);
    }

    static int valueAt(int address) {
        return ((address >> 8) ^ address) & 0xFF;
    }
}
