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

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.SystemRom;
import net.tilialacus.mpf2.core.TapeMaker;

/** Appends a BASIC listing or a binary file to a tape. */
public final class MakeTape {

    private static final String USAGE = """
            usage: mktape <tape> <name> <listing.bas>
                   mktape <tape> <name> <file.bin> <hex load address>
            The name is 1 to 6 letters or digits.""";

    private MakeTape() {
    }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    /** Returns the exit code; the tape is only touched if the whole entry can be made. */
    static int run(String[] args, PrintStream out, PrintStream err) {
        if (args.length < 3 || args.length > 4) {
            err.println(USAGE);
            return 2;
        }
        Path tape = Path.of(args[0]);
        String name = args[1];
        Path source = Path.of(args[2]);
        try {
            List<byte[]> blocks = args.length == 4
                    ? TapeMaker.binary(name, address(args[3]), Files.readAllBytes(source))
                    : TapeMaker.basic(rom(), name, Files.readString(source, StandardCharsets.UTF_8));
            FileTape file = new FileTape(tape);
            blocks.forEach(file::write);
            out.println("Added " + name.toUpperCase(Locale.ROOT) + " to " + tape);
            return 0;
        } catch (NoSuchFileException e) {
            err.println("mktape: no such file: " + e.getMessage());
            return 1;
        } catch (IOException | UncheckedIOException | IllegalArgumentException | IllegalStateException e) {
            err.println("mktape: " + e.getMessage() + (e.getCause() == null ? "" : ": " + e.getCause()));
            return 1;
        }
    }

    /** Accepts 4000, $4000 and 0x4000. */
    private static int address(String text) {
        return Integer.parseInt(text.replaceFirst("^(\\$|0[xX])", ""), 16);
    }

    private static SystemRom rom() {
        return SystemRom.fromClasspath().orElseThrow(
                () -> new IllegalStateException("BASIC listings need the ROM, which this build lacks"));
    }
}
