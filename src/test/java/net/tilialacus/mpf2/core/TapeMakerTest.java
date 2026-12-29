package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TapeMakerTest {

    @TempDir
    Path directory;

    private static SystemRom rom() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        return rom.get();
    }

    @Test
    void aBinaryIsAnAddressRecordThenPagesOfData() {
        List<byte[]> blocks = TapeMaker.binary("ab", 0x4000, new byte[300]);

        byte b = (byte) 0xA0;
        assertArrayEquals(new byte[] {(byte) 0xC1, (byte) 0xC2, b, b, b, b, 2, 0,
            0x00, 0x40, 0x2B, 0x41}, blocks.get(0));
        assertEquals(List.of(12, 264, 52), blocks.stream().map(block -> block.length).toList());
    }

    @Test
    void refusesBadNamesAndAddresses() {
        assertThrows(IllegalArgumentException.class, () -> TapeMaker.binary("TOOLONG", 0x4000, new byte[1]));
        assertThrows(IllegalArgumentException.class, () -> TapeMaker.binary("A", 0xBFFF, new byte[2]));
        assertThrows(IllegalArgumentException.class, () -> TapeMaker.binary("A", 0x4000, new byte[0]));
    }

    @Test
    void refusesAListingThatWouldRunSomething() {
        SystemRom any = new SystemRom(new byte[SystemRom.SIZE]);

        assertThrows(IllegalArgumentException.class, () -> TapeMaker.basic(any, "A", "10 END\nRUN"));
        assertThrows(IllegalArgumentException.class, () -> TapeMaker.basic(any, "A", "10 PRINT \"[\""));
    }

    @Test
    void theMonitorReadsBackABinary() {
        byte[] data = new byte[600];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) (i * 7);
        }
        FileTape tape = new FileTape(directory.resolve("binary.tape"));
        TapeMaker.binary("BIN", 0x4000, data).forEach(tape::write);
        Mpf2Machine machine = new Mpf2Machine(rom());
        machine.insertTape(tape);
        machine.run(2L * Mpf2Machine.CLOCK_HZ);

        PastedText.of("CALL -159\n4000.4257R \"BIN\"\n").strokes().forEach(machine.typist()::type);
        machine.run(20L * Mpf2Machine.CLOCK_HZ);

        byte[] loaded = new byte[data.length];
        for (int i = 0; i < loaded.length; i++) {
            loaded[i] = (byte) machine.bus().read(0x4000 + i);
        }
        assertArrayEquals(data, loaded);
    }

    @Test
    void aVeryShortLastPageIsListedAndLoaded() {
        byte[] data = new byte[257];
        data[256] = 0x60;
        List<byte[]> blocks = TapeMaker.binary("A", 0x4000, data);
        assertEquals(List.of(new TapeContents.Entry(TapeContents.Kind.NAMED, "A", 257)), TapeContents.of(blocks));

        FileTape tape = new FileTape(directory.resolve("short.tape"));
        blocks.forEach(tape::write);
        Mpf2Machine machine = new Mpf2Machine(rom());
        machine.insertTape(tape);
        machine.run(2L * Mpf2Machine.CLOCK_HZ);
        PastedText.of("CALL -159\n4000.4100R \"A\"\n").strokes().forEach(machine.typist()::type);
        machine.run(20L * Mpf2Machine.CLOCK_HZ);

        assertEquals(0x60, machine.bus().read(0x4100));
    }

    @Test
    void aListingBecomesAProgramThatLoadsAndRuns() {
        FileTape tape = new FileTape(directory.resolve("basic.tape"));
        TapeMaker.basic(rom(), "SUM", "10 A = 20\n\n20 POKE 768, A + 22\n").forEach(tape::write);
        Mpf2Machine machine = new Mpf2Machine(rom());
        machine.insertTape(tape);
        machine.run(2L * Mpf2Machine.CLOCK_HZ);

        PastedText.of("LOAD T \"SUM\"\nRUN\n").strokes().forEach(machine.typist()::type);
        machine.run(20L * Mpf2Machine.CLOCK_HZ);

        assertEquals(42, machine.bus().read(768));
    }
}
