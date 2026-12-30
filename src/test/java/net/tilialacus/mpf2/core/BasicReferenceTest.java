package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.io.TempDir;

/** Keeps {@code docs/basic.md} true: its examples are run on the ROM. */
class BasicReferenceTest {

    private static final Path REFERENCE = Path.of("docs/basic.md");
    private static final Pattern EXAMPLE = Pattern.compile(
            "### ([^\\n]+)\\n(?:(?!###|```).)*```basic\\n(.*?)```(?:\\s*```text\\n(.*?)```)?",
            Pattern.DOTALL);
    /** Where the keyword table starts in the ROM, and how many words it has. */
    private static final int KEYWORDS = 0xC3B0;
    private static final int KEYWORD_COUNT = 112;

    @TempDir
    Path directory;

    private static SystemRom rom() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        return rom.get();
    }

    @TestFactory
    Stream<DynamicTest> everyExampleRunsAsShown() throws IOException {
        Matcher examples = EXAMPLE.matcher(Files.readString(REFERENCE));
        List<String[]> found = examples.results()
                .map(r -> new String[] {r.group(1), r.group(2), r.group(3)})
                .toList();
        assertTrue(found.size() > 50, "examples found: " + found.size());
        // Each on a tape of its own: RECALL reads whatever comes first.
        return IntStream.range(0, found.size()).mapToObj(i -> DynamicTest.dynamicTest(found.get(i)[0],
                () -> check(directory.resolve(i + ".tape"), found.get(i)[1], found.get(i)[2])));
    }

    private void check(Path tape, String program, String expected) {
        BasicConsole console = new BasicConsole(rom());
        console.machine.insertTape(new FileTape(tape));

        String printed = console.paste(program);

        // What follows the first RUN, apart from empty lines and bare prompts.
        int run = printed.indexOf("RUN");
        assertTrue(run >= 0, "the example never says RUN: " + printed);
        String after = printed.substring(printed.indexOf('\n', run) + 1);
        assertEquals(tidy(expected == null ? "" : expected), tidy(after));
    }

    private static String tidy(String text) {
        return String.join("\n", text.lines()
                .map(String::stripTrailing)
                .filter(line -> !line.isEmpty() && !line.equals(">"))
                .toList());
    }

    @Test
    void mpShowsTheSecondScreenAndMaTheFirst() {
        BasicConsole console = new BasicConsole(rom());

        console.paste("MP");
        assertTrue(console.machine.bus().switches().pageTwo());

        console.paste("MA");
        assertTrue(!console.machine.bus().switches().pageTwo());
    }

    @Test
    void shloadLoadsAShapeTableFromTheTapeToBelowHimem() {
        FileTape tape = new FileTape(directory.resolve("shapes.tape"));
        tape.write(new byte[] {6, 0});                       // the table's length, less one
        tape.write(new byte[] {1, 0, 4, 0, 0x2D, 0x2D, 0});  // one shape, a short line
        BasicConsole console = new BasicConsole(rom());
        console.machine.insertTape(tape);

        String printed = console.paste("""
                10 SHLOAD
                20 HGR:HCOLOR=3:SCALE=1:ROT=0:DRAW 1 AT 0,0
                30 PRINT PEEK(8192)
                40 PRINT PEEK(232)+256*PEEK(233)-PEEK(115)-256*PEEK(116)
                RUN""");

        assertTrue(printed.contains("\n15\n0\n"), printed);
    }

    @Test
    void chr242SwitchesOneCharacterToTheGraphicSet() {
        BasicConsole console = new BasicConsole(rom());

        console.paste("HOME:PRINT CHR$(242);CHR$(222);CHR$(222)");

        boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
        HiRes.decode(console.machine.bus(), pixels);
        // The top row then holds a filled dot followed by a thin caret.
        int dot = lit(pixels, 0);
        int caret = lit(pixels, 1);
        assertTrue(dot > 20 && caret < 10, "lit pixels: " + dot + " and " + caret);
    }

    /** Lit pixels in a character cell of the top row. */
    private static int lit(boolean[] pixels, int column) {
        int lit = 0;
        for (int y = 0; y < 8; y++) {
            for (int x = 0; x < 7; x++) {
                lit += pixels[y * HiRes.WIDTH + column * 7 + x] ? 1 : 0;
            }
        }
        return lit;
    }

    @Test
    void everyKeywordInTheRomIsMentioned() throws IOException {
        SystemRom rom = rom();
        String reference = Files.readString(REFERENCE);
        StringBuilder word = new StringBuilder();
        int count = 0;
        for (int address = KEYWORDS; count < KEYWORD_COUNT; address++) {
            int value = rom.read(address);
            word.append((char) (value & 0x7F));
            if ((value & 0x80) != 0) {
                String keyword = word.toString();
                word.setLength(0);
                count++;
                // Operators and words that only occur inside other commands.
                if (keyword.length() > 1 && !List.of("AT", "NOT", "AND", "OR").contains(keyword)) {
                    assertTrue(reference.contains(keyword), "missing: " + keyword);
                }
            }
        }
        assertEquals(KEYWORD_COUNT, count);
    }
}
