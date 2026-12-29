package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import net.tilialacus.mpf2.core.TapeContents.Entry;
import net.tilialacus.mpf2.core.TapeContents.Kind;
import org.junit.jupiter.api.Test;

class TapeContentsTest {

    /** A record named "AB" with the given number and amount of data. */
    private static byte[] record(int number, int data) {
        byte[] block = new byte[8 + data];
        byte[] name = {(byte) 0xC1, (byte) 0xC2, (byte) 0xA0, (byte) 0xA0, (byte) 0xA0, (byte) 0xA0};
        System.arraycopy(name, 0, block, 0, name.length);
        block[7] = (byte) number;
        return block;
    }

    @Test
    void theRecordsOfAProgramMakeOneEntry() {
        List<byte[]> blocks = List.of(record(0, 4), record(1, 256), record(2, 10), record(0, 4));

        assertEquals(List.of(new Entry(Kind.NAMED, "AB", 266), new Entry(Kind.NAMED, "AB", 0)),
                TapeContents.of(blocks));
    }

    @Test
    void anAppleProgramIsItsHeaderAndTheProgram() {
        List<byte[]> blocks = List.of(new byte[] {9, 0, 0}, new byte[10]);

        assertEquals(List.of(new Entry(Kind.APPLE_BASIC, "", 10)), TapeContents.of(blocks));
    }

    @Test
    void otherBlocksAreListedAsData() {
        List<byte[]> blocks = List.of(new byte[] {9, 0, 0}, new byte[5]);

        assertEquals(List.of(new Entry(Kind.DATA, "", 3), new Entry(Kind.DATA, "", 5)),
                TapeContents.of(blocks));
    }
}
