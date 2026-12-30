package net.tilialacus.mpf2.core;

import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * The MPF-II memory map: RAM up to $BFFF, I/O at $C000-$C0FF, and above that
 * either the system ROM or the RAM underneath it.
 */
public final class Mpf2Bus implements Bus {

    private static final int IO_START = 0xC000;
    private static final int UPPER_START = 0xC100;
    private static final int KEYBOARD_ROWS = 0xC000; // write
    private static final int KEYBOARD_COLUMNS = 0xC010; // read
    private static final int TAPE_OUTPUT = 0xC020;
    private static final int SPEAKER = 0xC030;
    private static final int UNUSED_START = 0xC080;

    private final byte[] ram = new byte[0x10000];
    private final SystemRom rom;
    private final SoftSwitches switches = new SoftSwitches();
    private final KeyboardMatrix keyboard = new KeyboardMatrix();
    /** The byte last written to $C000: the keyboard rows, and the printer's data. */
    private int keyboardRows;
    /** Where the printer's bytes go; nowhere without a printer. */
    private IntConsumer printer = value -> { };
    /** What a read of an address nothing drives returns. */
    private IntSupplier floating = () -> 0;

    /** The tape input, bit 7 of $C010. */
    private BooleanSupplier tapeInput = () -> false;

    /** Told of each change of the tape output. */
    private Runnable tapeOutput = () -> { };

    /** Told of each flip of the speaker. */
    private Runnable speaker = () -> { };

    public Mpf2Bus(SystemRom rom) {
        this.rom = rom;
    }

    /** As after the power has been off: nothing left in RAM, switches and rows clear. */
    void clear() {
        Arrays.fill(ram, (byte) 0);
        switches.reset();
        keyboardRows = 0;
    }

    public SoftSwitches switches() {
        return switches;
    }

    public KeyboardMatrix keyboard() {
        return keyboard;
    }

    void setPrinter(IntConsumer sink) {
        printer = sink;
    }

    void setTapeInput(BooleanSupplier source) {
        tapeInput = source;
    }

    void setTapeOutput(Runnable flip) {
        tapeOutput = flip;
    }

    void setSpeaker(Runnable flip) {
        speaker = flip;
    }

    void setFloating(IntSupplier source) {
        floating = source;
    }

    @Override
    public int read(int address) {
        int a = address & 0xFFFF;
        if (a < IO_START) {
            return ram[a] & 0xFF;
        }
        if (a < UPPER_START) {
            return readIo(a);
        }
        return switches.ramBank() ? ram[a] & 0xFF : rom.read(a);
    }

    @Override
    public void write(int address, int value) {
        int a = address & 0xFFFF;
        if (a < IO_START) {
            ram[a] = (byte) value;
        } else if (a < UPPER_START) {
            writeIo(a, value & 0xFF);
        } else if (switches.ramBank()) {
            ram[a] = (byte) value;
        }
    }

    private int readIo(int address) {
        if (address == KEYBOARD_COLUMNS) {
            return keyboard.scan(keyboardRows, switches.ctrlReadEnabled()) | (tapeInput.getAsBoolean() ? 0x80 : 0);
        }
        // Reading flips the output; writing touches twice, which leaves it.
        if (address == TAPE_OUTPUT) {
            tapeOutput.run();
        } else if (address == SPEAKER) {
            speaker.run();
        }
        // The speaker, the switches and the unused upper half leave the data
        // lines to the video circuit, as MAME has it.
        int value = address == SPEAKER || isSoftSwitch(address) || address >= UNUSED_START
                ? floating.getAsInt() : 0;
        if (isSoftSwitch(address)) {
            touch(address);
        }
        return value;
    }

    private void writeIo(int address, int value) {
        if (isSoftSwitch(address)) {
            touch(address);
        }
        if (address == KEYBOARD_ROWS) {
            keyboardRows = value;
        }
    }

    /** The printer takes its byte as the strobe goes from high to low. */
    private void touch(int address) {
        boolean high = switches.printerStrobe();
        switches.access(address);
        if (high && !switches.printerStrobe()) {
            printer.accept(keyboardRows);
        }
    }

    private static boolean isSoftSwitch(int address) {
        return (address & 0xFFF0) == 0xC050;
    }
}
