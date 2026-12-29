package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class TapeTrapTest extends CpuTestBase {

    private final Deque<byte[]> blocks = new ArrayDeque<>();
    private final Tape tape = new Tape() {
        @Override
        public void write(byte[] block) {
            blocks.add(block);
        }

        @Override
        public Optional<byte[]> read() {
            return Optional.ofNullable(blocks.poll());
        }

        @Override
        public void rewind() {
        }
    };
    private final TapeTrap trap = new TapeTrap(memory, cpu);

    /** Calls a ROM routine from $0200 for the range $0300-$0302. */
    private void call(int routine) {
        program(0x20, routine & 0xFF, routine >> 8);
        poke(0x3C, 0x00, 0x03, 0x02, 0x03);
        cpu.step();
        trap.intercept(tape);
    }

    @Test
    void writeSavesTheRangeAndReturns() {
        poke(0x0300, 1, 2, 3, 4);

        call(TapeTrap.WRITE_ENTRY);

        assertArrayEquals(new byte[] {1, 2, 3}, blocks.peek());
        assertEquals(0x0203, cpu.pc());
        assertEquals(0x03, memory.read(0x3C));
    }

    @Test
    void readFillsTheRangeAndReturns() {
        blocks.add(new byte[] {9, 8, 7});

        call(TapeTrap.READ_ENTRY);

        assertEquals(7, memory.read(0x0302));
        assertEquals(0x0203, cpu.pc());
    }

    @Test
    void aBlockOfTheWrongSizeGoesToTheRomsErrorMessage() {
        blocks.add(new byte[] {9, 8, 7, 6});

        call(TapeTrap.READ_ENTRY);

        assertEquals(TapeTrap.READ_ERROR, cpu.pc());
        assertEquals(0, memory.read(0x0303));
    }

    private void at(int address) {
        cpu.setPc(address);
        trap.intercept(tape);
    }

    @Test
    void aRecordIsCollectedFromItsRangesIntoOneBlock() {
        poke(0x0300, 1, 2, 3);
        at(TapeTrap.RECORD_LEADER);

        poke(0x3C, 0x00, 0x03, 0x01, 0x03);
        at(TapeTrap.RECORD_WRITE_RANGE);
        poke(0x3E, 0x02, 0x03);
        at(TapeTrap.RECORD_WRITE_RANGE);
        at(TapeTrap.RECORD_CHECKSUM);

        assertArrayEquals(new byte[] {1, 2, 3}, blocks.peek());
        assertEquals(TapeTrap.RECORD_WRITTEN, cpu.pc());
    }

    @Test
    void aRecordIsHandedOutRangeByRangeAndShortBlocksAreSkipped() {
        blocks.add(new byte[3]);
        blocks.add(new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12});

        at(TapeTrap.RECORD_SYNC);
        assertEquals(TapeTrap.RECORD_FOUND, cpu.pc());
        poke(0x3C, 0x00, 0x03, 0x07, 0x03);
        at(TapeTrap.RECORD_READ_RANGE);
        poke(0x3E, 0x0B, 0x03);
        at(TapeTrap.RECORD_READ_RANGE);
        at(TapeTrap.CHECKSUM_READ);

        assertEquals(12, memory.read(0x030B));
        assertEquals(TapeTrap.CHECKSUM_COMPARE, cpu.pc());
    }

    @Test
    void readingPastTheEndIsLeftToTheRom() {
        call(TapeTrap.READ_ENTRY);

        assertEquals(TapeTrap.READ_ENTRY, cpu.pc());
    }
}
