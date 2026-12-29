package net.tilialacus.mpf2.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import net.tilialacus.mpf2.asm.Assembler;

/** Builds the blocks of a named ({@code SAVE T}) tape entry without a running emulator window. */
public final class TapeMaker {

    private static final Pattern NAME = Pattern.compile("[A-Z0-9]{1,6}");
    private static final Pattern NUMBERED_LINE = Pattern.compile("\\s*(\\d+)\\s*(.*)");
    private static final int LONGEST_LINE = 239;
    private static final int PROGRAM_POINTER = 0x67;
    private static final int RAM_END = 0xC000;
    private static final int RECORD_DATA = 256;
    private static final int PROGRAM_END_POINTER = 0xAF;
    private static final int SCREEN = 0x2000;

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
        List<byte[]> blocks = new ArrayList<>();
        Mpf2Machine machine = machine(rom, blocks);
        type(machine, listing.strip() + "\n");
        Set<Integer> stored = storedLines(machine.bus());
        if (!stored.equals(lines)) {
            Set<Integer> missing = new TreeSet<>(lines);
            missing.removeAll(stored);
            throw new IllegalStateException("BASIC did not take these lines: " + missing);
        }
        save(machine, tapeName, blocks);
        return blocks;
    }

    /**
     * The blocks for machine code that loads and starts like a BASIC program,
     * with {@code LOAD T} and {@code RUN}. The program is one line calling a
     * loader, stored behind it together with the code, which the loader copies
     * to its own address before jumping there.
     */
    public static List<byte[]> runnable(SystemRom rom, String name, int address, byte[] code) {
        String tapeName = checkName(name);
        if (code.length == 0 || address < 0 || address + code.length > RAM_END) {
            throw new IllegalArgumentException(
                    "%d bytes at $%04X do not fit in RAM below $C000".formatted(code.length, address));
        }
        List<byte[]> blocks = new ArrayList<>();
        Mpf2Machine machine = machine(rom, blocks);
        Bus bus = machine.bus();
        int start = word(bus, PROGRAM_POINTER);
        // Link, line number, CALL, the address, end of line, end of program.
        int loader = start + 8;
        while (loader != start + 8 + Integer.toString(loader).length()) {
            loader = start + 8 + Integer.toString(loader).length();
        }
        byte[] copy = loader(loader, address, code.length);
        int end = loader + copy.length + code.length;
        if (end > SCREEN) {
            throw new IllegalArgumentException(
                    "%d bytes are too many to load as a program".formatted(code.length));
        }
        if (address < end && address + code.length > start) {
            throw new IllegalArgumentException(
                    "Code at $%04X would be copied over the program loading it".formatted(address));
        }

        type(machine, "10 CALL " + loader + "\n");
        if (word(bus, PROGRAM_END_POINTER) != loader) {
            throw new IllegalStateException("BASIC did not take the CALL line");
        }
        for (int i = 0; i < copy.length; i++) {
            bus.write(loader + i, copy[i]);
        }
        for (int i = 0; i < code.length; i++) {
            bus.write(loader + copy.length + i, code[i]);
        }
        bus.write(PROGRAM_END_POINTER, end);
        bus.write(PROGRAM_END_POINTER + 1, end >> 8);
        save(machine, tapeName, blocks);
        return blocks;
    }

    /** Copies what follows it to {@code to}, then jumps there. Can be run again. */
    private static byte[] loader(int at, int to, int length) {
        int pages = length / 256;
        int rest = length % 256;
        StringBuilder source = new StringBuilder(" .org " + at + "\n");
        if (pages > 0) {
            // The loop moves its own addresses on, so set them first.
            source.append("""
                     LDA #>code
                     STA full+2
                     LDA #>%1$d
                     STA full+5
                     LDX #%2$d
                     LDY #0
                    full:
                     LDA code,Y
                     STA %1$d,Y
                     INY
                     BNE full
                     INC full+2
                     INC full+5
                     DEX
                     BNE full
                    """.formatted(to, pages));
        }
        if (rest > 0) {
            source.append("""
                     LDY #0
                    last:
                     LDA code+%2$d,Y
                     STA %1$d,Y
                     INY
                     CPY #%3$d
                     BNE last
                    """.formatted(to + pages * 256, pages * 256, rest));
        }
        source.append(" JMP ").append(to).append("\ncode:\n");
        return Assembler.assemble(source.toString()).code();
    }

    /** A started machine whose tape collects what is saved. */
    private static Mpf2Machine machine(SystemRom rom, List<byte[]> blocks) {
        if (!rom.isMpfIi()) {
            throw new IllegalArgumentException("Making a BASIC program needs the MPF-II ROM");
        }
        Mpf2Machine machine = new Mpf2Machine(rom);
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
        return machine;
    }

    private static void save(Mpf2Machine machine, String tapeName, List<byte[]> blocks) {
        type(machine, "SAVE T \"" + tapeName + "\"\n");
        seconds(machine, 10);
        if (blocks.size() < 2) {
            throw new IllegalStateException("The ROM did not save the program");
        }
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
