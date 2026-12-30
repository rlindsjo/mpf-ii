package net.tilialacus.mpf2.tool;

import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import net.tilialacus.mpf2.asm.Assembler;
import net.tilialacus.mpf2.asm.Program;
import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TapeMaker;

/** Appends a BASIC listing, assembly source or a binary file to a tape. */
public final class MakeTape {

    private static final String USAGE = """
            usage: mktape <tape> <name> <listing.bas>
                   mktape <tape> <name> <source.asm>
                   mktape <tape> <name> <file.bin> <hex load address>
                   mktape <tape> <name> <file.bin> <hex address> run
            With run, the binary loads with LOADT and RUN and starts at its address.
            The name is 1 to 6 letters or digits.""";

    private MakeTape() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    /** Returns the exit code; the tape is only touched if the whole entry can be made. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length < 3 || args.length > 5 || args.length == 5 && !args[4].equals("run")) {
            err.println(USAGE);
            return 2;
        }
        Path tape = Path.of(args[0]);
        String name = args[1];
        Path source = Path.of(args[2]);
        try {
            List<byte[]> blocks;
            String howToRun = null;
            if (source.toString().toLowerCase(Locale.ROOT).endsWith(".asm")) {
                if (args.length > 3) {
                    err.println("mktape: an .asm file gives its own address with .org");
                    return 2;
                }
                Program program = Assembler.assemble(Files.readString(source, StandardCharsets.UTF_8));
                blocks = TapeMaker.runnable(rom(), name, program.origin(), program.code());
                howToRun = loadAndRun(name);
            } else if (args.length == 5) {
                blocks = TapeMaker.runnable(rom(), name, address(args[3]), Files.readAllBytes(source));
                howToRun = loadAndRun(name);
            } else if (args.length == 4) {
                int address = address(args[3]);
                byte[] data = Files.readAllBytes(source);
                blocks = TapeMaker.binary(name, address, data);
                howToRun = howToRun(name, address, data.length);
            } else {
                blocks = TapeMaker.basic(rom(), name, Files.readString(source, StandardCharsets.UTF_8));
            }
            FileTape file = new FileTape(tape);
            blocks.forEach(file::write);
            out.println("Added " + name.toUpperCase(Locale.ROOT) + " to " + tape);
            if (howToRun != null) {
                out.println(howToRun);
            }
            return 0;
        } catch (NoSuchFileException e) {
            err.println("mktape: no such file: " + e.getMessage());
            return 1;
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
            err.println("mktape: " + e.getMessage() + (e.getCause() == null ? "" : ": " + e.getCause()));
            return 1;
        }
    }

    private static String loadAndRun(String name) {
        return "Run it with:%n    LOADT \"%s\"%n    RUN".formatted(name.toUpperCase(Locale.ROOT));
    }

    /** What to type to load and start a binary from the monitor. */
    private static String howToRun(String name, int address, int length) {
        return "Run it with:%n    CALL -159%n    %04X.%04XR \"%s\"%n    %04XG".formatted(
                address, address + length - 1, name.toUpperCase(Locale.ROOT), address);
    }

    /** Accepts 4000, $4000 and 0x4000. */
    private static int address(String text) {
        return Integer.parseInt(text.replaceFirst("^(\\$|0[xX])", ""), 16);
    }

    private static SystemRom rom() {
        return SystemRom.fromClasspath().orElseThrow(
                () -> new IllegalStateException("BASIC listings and assembly source need the ROM, which this build lacks"));
    }
}
