package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileTapeTest {

    @TempDir
    Path directory;

    private Path file() {
        return directory.resolve("test.tape");
    }

    @Test
    void storesAHeaderThenEachBlockAsADataRecord() throws IOException {
        new FileTape(file()).write(new byte[] {7, 8});
        new FileTape(file()).write(new byte[] {9});

        assertArrayEquals(new byte[] {'M', 'P', 'F', 'T', 1, 'D', 2, 0, 7, 8, 'D', 1, 0, 9},
                Files.readAllBytes(file()));
    }

    @Test
    void skipsNamesAndOtherRecords() throws IOException {
        Files.write(file(), new byte[] {'M', 'P', 'F', 'T', 1,
            'N', 2, 0, 'h', 'i', 'D', 1, 0, 9, '?', 0, 0});
        FileTape tape = new FileTape(file());

        assertArrayEquals(new byte[] {9}, tape.read().orElseThrow());
        assertTrue(tape.read().isEmpty());
    }

    @Test
    void leavesAFileThatIsNotATapeAlone() throws IOException {
        Files.writeString(file(), "shopping list");

        assertThrows(UncheckedIOException.class, () -> new FileTape(file()).write(new byte[1]));
        assertEquals("shopping list", Files.readString(file()));
    }

    @Test
    void readsBlocksInOrderAndAgainAfterRewind() {
        FileTape tape = new FileTape(file());
        tape.write(new byte[] {1});
        tape.write(new byte[300]);

        assertArrayEquals(new byte[] {1}, tape.read().orElseThrow());
        assertArrayEquals(new byte[300], tape.read().orElseThrow());
        assertTrue(tape.read().isEmpty());
        tape.rewind();
        assertArrayEquals(new byte[] {1}, tape.read().orElseThrow());
    }

    @Test
    void listingTheBlocksDoesNotMoveTheTape() {
        FileTape tape = new FileTape(file());
        tape.write(new byte[] {1});
        tape.write(new byte[] {2});
        tape.read();

        assertEquals(2, tape.blocks().size());
        assertArrayEquals(new byte[] {2}, tape.read().orElseThrow());
    }

    @Test
    void aMissingFileIsAnEmptyTape() {
        assertTrue(new FileTape(file()).read().isEmpty());
    }

    @Test
    void rejectsACutOffFile() throws IOException {
        Files.write(file(), new byte[] {'M', 'P', 'F', 'T', 1, 'D', 5, 0, 1});

        assertThrows(UncheckedIOException.class, () -> new FileTape(file()).read());
    }
}
