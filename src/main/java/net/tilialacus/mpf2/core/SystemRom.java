package net.tilialacus.mpf2.core;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Optional;
import java.util.zip.CRC32;

/**
 * The 16 KB system ROM image. Offset 0 corresponds to address $C000; the first
 * 256 bytes are hidden behind the I/O window.
 */
public final class SystemRom {

    public static final int SIZE = 0x4000;
    public static final String RESOURCE = "/roms/mpf_ii.rom";
    private static final long MPF_II_CRC = 0x8780189FL;

    private final byte[] image;

    public SystemRom(byte[] image) {
        if (image.length != SIZE) {
            throw new IllegalArgumentException(
                    "ROM image must be " + SIZE + " bytes, was " + image.length);
        }
        this.image = image.clone();
    }

    /** Loads the ROM packaged with the application, if one was present at build time. */
    public static Optional<SystemRom> fromClasspath() {
        return fromResource(RESOURCE);
    }

    static Optional<SystemRom> fromResource(String name) {
        try (InputStream in = SystemRom.class.getResourceAsStream(name)) {
            return in == null
                    ? Optional.empty()
                    : Optional.of(new SystemRom(in.readAllBytes()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Whether this is the known MPF-II ROM, whose routines can be relied on. */
    boolean isMpfIi() {
        CRC32 crc = new CRC32();
        crc.update(image);
        return crc.getValue() == MPF_II_CRC;
    }

    int read(int address) {
        return image[address - 0xC000] & 0xFF;
    }
}
