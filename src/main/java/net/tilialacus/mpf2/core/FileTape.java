package net.tilialacus.mpf2.core;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * A tape kept in a binary file. After the four bytes {@code MPFT} and a version
 * byte come records: a type, the payload length (two bytes, low one first) and
 * the payload. {@code D} records are the tape's blocks. {@code N} records name
 * whatever follows them, in UTF-8; the machine skips those, and any other type,
 * so tools can add to a tape without changing its data.
 *
 * <p>A missing file is an empty tape, created by the first write. The file is
 * read afresh each time, so nothing is cached.
 */
public final class FileTape implements Tape {

    private static final byte[] HEADER = {'M', 'P', 'F', 'T', 1};
    private static final int DATA = 'D';
    private static final int MAX_BLOCK = 0xFFFF;

    private final Path file;
    /** Offset of the next record to read. */
    private int position = HEADER.length;

    public FileTape(Path file) {
        this.file = file;
    }

    @Override
    public void write(byte[] block) {
        if (block.length > MAX_BLOCK) {
            throw new IllegalArgumentException("Block too long: " + block.length);
        }
        byte[] tape = contents(); // refuses to append to a file that is not a tape
        ByteBuffer record = ByteBuffer.allocate(HEADER.length + 3 + block.length);
        if (tape.length == 0) {
            record.put(HEADER);
        }
        record.put((byte) DATA).put((byte) block.length).put((byte) (block.length >> 8)).put(block);
        try {
            Files.write(file, Arrays.copyOf(record.array(), record.position()),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write tape " + file, e);
        }
    }

    /** Every block on the tape, without moving the read position. */
    public List<byte[]> blocks() {
        FileTape copy = new FileTape(file);
        List<byte[]> blocks = new ArrayList<>();
        for (Optional<byte[]> block = copy.read(); block.isPresent(); block = copy.read()) {
            blocks.add(block.get());
        }
        return blocks;
    }

    @Override
    public Optional<byte[]> read() {
        byte[] tape = contents();
        while (position < tape.length) {
            int start = position + 3;
            if (start > tape.length) {
                throw invalid();
            }
            int type = tape[position];
            int end = start + ((tape[position + 1] & 0xFF) | (tape[position + 2] & 0xFF) << 8);
            if (end > tape.length) {
                throw invalid();
            }
            position = end;
            if (type == DATA) {
                return Optional.of(Arrays.copyOfRange(tape, start, end));
            }
        }
        return Optional.empty();
    }

    @Override
    public void rewind() {
        position = HEADER.length;
    }

    /** Winds to block number {@code block}, counting from 0. */
    public void seek(int block) {
        rewind();
        for (int i = 0; i < block; i++) {
            read();
        }
    }

    /** The whole file, checked for the header; empty if there is no file yet. */
    private byte[] contents() {
        byte[] tape;
        try {
            tape = Files.exists(file) ? Files.readAllBytes(file) : new byte[0];
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read tape " + file, e);
        }
        if (tape.length > 0 && (tape.length < HEADER.length
                || !Arrays.equals(tape, 0, HEADER.length, HEADER, 0, HEADER.length))) {
            throw invalid();
        }
        return tape;
    }

    private UncheckedIOException invalid() {
        return new UncheckedIOException(new IOException("Not a tape file, or cut short: " + file));
    }
}
