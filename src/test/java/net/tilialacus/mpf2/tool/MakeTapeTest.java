package net.tilialacus.mpf2.tool;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.TapeContents;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MakeTapeTest {

    @TempDir
    Path directory;

    private final ByteArrayOutputStream messages = new ByteArrayOutputStream();

    private int run(String... args) {
        PrintStream stream = new PrintStream(messages);
        return MakeTape.run(args, stream, stream);
    }

    private String file(String name) {
        return directory.resolve(name).toString();
    }

    @Test
    void eachRunAppendsOneEntry() throws IOException {
        Files.write(directory.resolve("code.bin"), new byte[10]);

        assertEquals(0, run(file("t.tape"), "one", file("code.bin"), "$4000"));
        assertEquals(0, run(file("t.tape"), "two", file("code.bin"), "0x5000"));

        var entries = TapeContents.of(new FileTape(directory.resolve("t.tape")).blocks());
        assertEquals("ONE", entries.get(0).name());
        assertEquals("TWO", entries.get(1).name());
        assertEquals(10, entries.get(1).bytes());
    }

    @Test
    void assemblySourceIsAssembledWhereItSays() throws IOException {
        Files.writeString(directory.resolve("hi.asm"), " .org $5000\n RTS\n");

        assumeTrue(SystemRom.fromClasspath().isPresent(), "system ROM is not available");

        assertEquals(0, run(file("t.tape"), "hi", file("hi.asm")));
        assertEquals(2, run(file("t.tape"), "hi", file("hi.asm"), "4000"));

        var entries = TapeContents.of(new FileTape(directory.resolve("t.tape")).blocks());
        assertEquals(1, entries.size());
        assertTrue(messages.toString().contains("LOADT \"HI\""));
    }

    @Test
    void aBinaryWithRunLoadsLikeAProgram() throws IOException {
        assumeTrue(SystemRom.fromClasspath().isPresent(), "system ROM is not available");
        Files.write(directory.resolve("code.bin"), new byte[] {0x60});

        assertEquals(0, run(file("t.tape"), "code", file("code.bin"), "4000", "run"), messages.toString());

        assertTrue(messages.toString().contains("LOADT \"CODE\""), messages.toString());
        var entries = TapeContents.of(new FileTape(directory.resolve("t.tape")).blocks());
        assertEquals("CODE", entries.get(0).name());
    }

    @Test
    void failuresLeaveNoTape() {
        assertEquals(1, run(file("t.tape"), "X", file("missing.bin"), "4000"));
        assertEquals(1, run(file("t.tape"), "X", file("missing.bin"), "zz"));

        assertFalse(Files.exists(directory.resolve("t.tape")));
        assertTrue(messages.toString().startsWith("mktape: no such file:"));
    }

    @Test
    void explainsItselfWhenArgumentsAreMissing() {
        assertEquals(2, run("t.tape"));

        assertTrue(messages.toString().startsWith("usage:"));
    }
}
