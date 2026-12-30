package net.tilialacus.mpf2.core;

import java.io.ByteArrayOutputStream;
import java.util.Optional;

/**
 * Stands in for the parts of the ROM that toggle and time the tape signal, and
 * leaves the rest of the ROM's tape logic running. Every transfer moves the bytes
 * from the address in $3C/$3D up to and including the one in $3E/$3F.
 *
 * <p>The ROM has two formats. {@code SAVE A}, {@code LOAD A} and the monitor call
 * a general write and read routine, one tape block per call. {@code SAVE T} and
 * {@code LOAD T} write records of an 8 byte header (name, last record number,
 * record number) followed by data; here each record is one tape block, and the
 * ROM itself looks for the wanted name.
 */
final class TapeTrap {

    static final int WRITE_ENTRY = 0xFECD;
    static final int READ_ENTRY = 0xFEFD;
    /**
     * Where {@code SHLOAD} reads the shape table that follows its length: it waits
     * for the signal itself and then enters the read routine part way in.
     */
    static final int SHAPE_READ = 0xEB34;
    /** Where the ROM prints ERR for a bad read, and then returns. */
    static final int READ_ERROR = 0xFF2D;

    // SAVE T
    static final int RECORD_LEADER = 0xECBA;
    static final int RECORD_START = 0xECC7;
    static final int RECORD_WRITE_RANGE = 0xED2A;
    static final int RECORD_CHECKSUM = 0xECF4;
    static final int RECORD_WRITTEN = 0xECF7;
    // LOAD T
    static final int SEARCH_START = 0xEDB9;
    static final int RECORD_SYNC = 0xEDCA;
    static final int RECORD_FOUND = 0xEDD6; // prints the header read before this one
    static final int SYNC_BIT = 0xEDD9;
    static final int HEADER_START = 0xEDE6;
    static final int RECORD_READ_RANGE = 0xEE20;
    static final int CHECKSUM_READ = 0xEDF8;
    static final int CHECKSUM_COMPARE = 0xEDFB;
    static final int RECORD_ERROR = 0xEDFF;

    private static final int START_POINTER = 0x3C;
    private static final int END_POINTER = 0x3E;
    private static final int CHECKSUM = 0x2E;
    private static final int WANTED_NAME = 0x0474;
    private static final int BLANK = 0xA0;
    /** A header and one byte: the last part of a program can be that short. */
    private static final int SHORTEST_RECORD = 9;

    private final Bus bus;
    private final Cpu6502 cpu;
    private final ByteArrayOutputStream outgoing = new ByteArrayOutputStream();
    private byte[] incoming = new byte[0];
    private int taken;

    TapeTrap(Bus bus, Cpu6502 cpu) {
        this.bus = bus;
        this.cpu = cpu;
    }

    /** Forgets a record that was only partly transferred. */
    void reset() {
        outgoing.reset();
        incoming = new byte[0];
        taken = 0;
    }

    /**
     * If the CPU is at one of the intercepted addresses, does that step's work at
     * once. A read past the end of the tape is left to the ROM, which then waits
     * for a signal until Reset, as the machine would.
     */
    void intercept(Tape tape) {
        switch (cpu.pc()) {
            case WRITE_ENTRY -> write(tape);
            case READ_ENTRY, SHAPE_READ -> tape.read().ifPresent(this::load);
            case RECORD_LEADER -> {
                outgoing.reset();
                cpu.setPc(RECORD_START);
            }
            case RECORD_WRITE_RANGE -> {
                outgoing.writeBytes(takeRange());
                cpu.returnFromSubroutine();
            }
            case RECORD_CHECKSUM -> {
                tape.write(outgoing.toByteArray());
                outgoing.reset();
                cpu.setPc(RECORD_WRITTEN);
            }
            case SEARCH_START -> {
                // Asked for by name: look through the whole tape.
                if (bus.read(WANTED_NAME) != BLANK) {
                    tape.rewind();
                }
            }
            case RECORD_SYNC -> nextRecord(tape).ifPresent(record -> {
                incoming = record;
                taken = 0;
                cpu.setPc(RECORD_FOUND);
            });
            case SYNC_BIT -> cpu.setPc(HEADER_START);
            case RECORD_READ_RANGE -> {
                fillRange();
                cpu.returnFromSubroutine();
            }
            case CHECKSUM_READ -> {
                if (taken == incoming.length) {
                    cpu.setA(bus.read(CHECKSUM));
                    cpu.setPc(CHECKSUM_COMPARE);
                } else {
                    cpu.setPc(RECORD_ERROR);
                }
            }
            default -> {
            }
        }
    }

    private void write(Tape tape) {
        tape.write(takeRange());
        cpu.returnFromSubroutine();
    }

    private void load(byte[] block) {
        int start = pointer(START_POINTER);
        int length = length(start);
        for (int i = 0; i < Math.min(length, block.length); i++) {
            bus.write(start + i, block[i]);
        }
        finish(start + length);
        if (block.length == length) {
            cpu.returnFromSubroutine();
        } else {
            cpu.setPc(READ_ERROR);
        }
    }

    /** Skips blocks too short to be records. */
    private Optional<byte[]> nextRecord(Tape tape) {
        Optional<byte[]> block = tape.read();
        while (block.isPresent() && block.get().length < SHORTEST_RECORD) {
            block = tape.read();
        }
        return block;
    }

    private byte[] takeRange() {
        int start = pointer(START_POINTER);
        byte[] bytes = new byte[length(start)];
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) bus.read(start + i);
        }
        finish(start + bytes.length);
        return bytes;
    }

    private void fillRange() {
        int start = pointer(START_POINTER);
        int length = length(start);
        for (int i = 0; i < length && taken < incoming.length; i++) {
            bus.write(start + i, incoming[taken++]);
        }
        finish(start + length);
    }

    /** At least one byte, even if the end is before the start, as in the ROM. */
    private int length(int start) {
        return Math.max(1, pointer(END_POINTER) - start + 1);
    }

    private int pointer(int address) {
        return bus.read(address) | bus.read(address + 1) << 8;
    }

    /** Leaves the start pointer past the range, as the ROM routines do. */
    private void finish(int next) {
        bus.write(START_POINTER, next);
        bus.write(START_POINTER + 1, next >> 8);
    }
}
