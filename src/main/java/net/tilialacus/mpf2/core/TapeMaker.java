package net.tilialacus.mpf2.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

/** Builds the blocks of a named ({@code SAVE T}) tape entry without a running emulator window. */
public final class TapeMaker {

    private static final Pattern NAME = Pattern.compile("[A-Z0-9]{1,6}");
    private static final Pattern NUMBERED_LINE = Pattern.compile("\\s*(\\d+)\\s*(.*)");
    private static final int LONGEST_LINE = 239;
    private static final int PROGRAM_POINTER = 0x67;
    private static final int RAM_END = 0xC000;
    private static final int RECORD_DATA = 256;

    private TapeMaker() {
    }

    /**
     * The blocks for a memory image, as the monitor's {@code W} would write them:
     * a record holding the address range, then the data 256 bytes to a record.
     */
    public static List<byte[]> binary(String name, int address, byte[] data) {
        String tapeName = checkName(name);
        if (data.length == 0 || address < 0 || address + data.length > RAM_END) {
            throw new IllegalArgumentException(
                    "%d bytes at $%04X do not fit in RAM below $C000".formatted(data.length, address));
        }
        int end = address + data.length - 1;
        int last = (data.length - 1) / RECORD_DATA + 1;
        List<byte[]> blocks = new ArrayList<>();
        blocks.add(record(tapeName, last, 0,
                new byte[] {(byte) address, (byte) (address >> 8), (byte) end, (byte) (end >> 8)}, 0, 4));
        for (int number = 1; number <= last; number++) {
            int from = (number - 1) * RECORD_DATA;
            blocks.add(record(tapeName, last, number, data, from, Math.min(RECORD_DATA, data.length - from)));
        }
        return blocks;
    }

    /**
     * The blocks for a BASIC listing. The ROM does the work: the listing is typed
     * into a machine which then runs {@code SAVE T}, so the program is stored
     * exactly as the MPF-II would store it.
     */
    public static List<byte[]> basic(SystemRom rom, String name, String listing) {
        String tapeName = checkName(name);
        Set<Integer> lines = checkListing(listing);
        if (!rom.isMpfIi()) {
            throw new IllegalArgumentException("BASIC listings need the MPF-II ROM");
        }

        Mpf2Machine machine = new Mpf2Machine(rom);
        List<byte[]> blocks = new ArrayList<>();
        machine.insertTape(new Tape() {
            @Override
            public void write(byte[] block) {
                blocks.add(block);
            }

            @Override
            public Optional<byte[]> read() {
                return Optional.empty();
            }

            @Override
            public void rewind() {
            }
        });
        seconds(machine, 2);
        type(machine, listing.strip() + "\n");
        Set<Integer> stored = storedLines(machine.bus());
        if (!stored.equals(lines)) {
            Set<Integer> missing = new TreeSet<>(lines);
            missing.removeAll(stored);
            throw new IllegalStateException("BASIC did not take these lines: " + missing);
        }
        type(machine, "SAVE T \"" + tapeName + "\"\n");
        seconds(machine, 10);
        if (blocks.size() < 2) {
            throw new IllegalStateException("The ROM did not save the program");
        }
        return blocks;
    }

    private static String checkName(String name) {
        String upper = name.toUpperCase(Locale.ROOT);
        if (!NAME.matcher(upper).matches()) {
            throw new IllegalArgumentException("A tape name is 1 to 6 letters or digits: " + name);
        }
        return upper;
    }

    /** Returns the line numbers the program should end up with. */
    private static Set<Integer> checkListing(String listing) {
        Set<Integer> numbers = new TreeSet<>();
        for (String line : listing.lines().toList()) {
            if (line.isBlank()) {
                continue;
            }
            // A line without a number would be run at once instead of stored.
            var numbered = NUMBERED_LINE.matcher(line);
            if (!numbered.matches() || numbered.group(1).length() > 5) {
                throw new IllegalArgumentException("Line without a line number: " + line);
            }
            if (line.length() > LONGEST_LINE) {
                throw new IllegalArgumentException("Line too long: " + line);
            }
            int number = Integer.parseInt(numbered.group(1));
            if (numbered.group(2).isBlank()) {
                numbers.remove(number); // a bare number deletes the line
            } else {
                numbers.add(number);
            }
        }
        if (numbers.isEmpty()) {
            throw new IllegalArgumentException("The listing has no program lines");
        }
        Set<String> skipped = PastedText.of(listing).skipped();
        if (!skipped.isEmpty()) {
            throw new IllegalArgumentException("The MPF-II cannot type: " + String.join(" ", skipped));
        }
        return numbers;
    }

    /** Walks the program in memory: each line starts with a link and its number. */
    private static Set<Integer> storedLines(Bus bus) {
        Set<Integer> numbers = new TreeSet<>();
        int line = word(bus, PROGRAM_POINTER);
        for (int next = word(bus, line); next > line; line = next, next = word(bus, line)) {
            numbers.add(word(bus, line + 2));
        }
        return numbers;
    }

    private static int word(Bus bus, int address) {
        return bus.read(address) | bus.read(address + 1) << 8;
    }

    private static void type(Mpf2Machine machine, String text) {
        PastedText.of(text).strokes().forEach(machine.typist()::type);
        while (machine.typist().busy()) {
            seconds(machine, 1);
        }
        seconds(machine, 1);
    }

    private static void seconds(Mpf2Machine machine, int seconds) {
        machine.run((long) seconds * Mpf2Machine.CLOCK_HZ);
    }

    /** Name in screen characters, last and own record number, then the data. */
    private static byte[] record(String name, int last, int number, byte[] data, int from, int length) {
        byte[] block = new byte[8 + length];
        for (int i = 0; i < 6; i++) {
            block[i] = (byte) ((i < name.length() ? name.charAt(i) : ' ') | 0x80);
        }
        block[6] = (byte) last;
        block[7] = (byte) number;
        System.arraycopy(data, from, block, 8, length);
        return block;
    }
}
