package net.tilialacus.mpf2.core;

import static net.tilialacus.mpf2.core.HiResColour.BLACK;
import static net.tilialacus.mpf2.core.HiResColour.BLUE;
import static net.tilialacus.mpf2.core.HiResColour.GREEN;
import static net.tilialacus.mpf2.core.HiResColour.ORANGE;
import static net.tilialacus.mpf2.core.HiResColour.PURPLE;
import static net.tilialacus.mpf2.core.HiResColour.WHITE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class ColourTest {

    private final HiResColour[] pixels = new HiResColour[HiRes.WIDTH * HiRes.HEIGHT];

    private List<HiResColour> firstDots(Mpf2Bus bus, int count) {
        HiRes.decodeColour(bus, pixels);
        return List.of(Arrays.copyOf(pixels, count));
    }

    private static Mpf2Bus bus(int... bytes) {
        Mpf2Bus bus = new Mpf2Bus(new SystemRom(new byte[SystemRom.SIZE]));
        for (int i = 0; i < bytes.length; i++) {
            bus.write(0x2000 + i, bytes[i]);
        }
        return bus;
    }

    @Test
    void aLoneDotTakesItsColourFromItsColumnAndTheHighBit() {
        assertEquals(List.of(PURPLE, BLACK, BLACK, GREEN), firstDots(bus(0x09), 4));
        assertEquals(List.of(BLUE, BLACK, BLACK, ORANGE), firstDots(bus(0x89), 4));
    }

    @Test
    void neighbouringDotsAreWhite() {
        assertEquals(List.of(WHITE, WHITE, BLACK), firstDots(bus(0x03), 3));
    }

    @Test
    void everyOtherDotMakesASolidLineAlsoAcrossBytes() {
        // Columns 0, 2, 4, 6 of the first byte and 8, 10 of the second are all even.
        assertEquals(List.of(PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE, PURPLE,
                BLACK), firstDots(bus(0x55, 0x0A), 12));
    }

    @Test
    void aGapBetweenWhiteDotsStaysBlack() {
        assertEquals(List.of(WHITE, WHITE, BLACK, WHITE, WHITE), firstDots(bus(0x1B), 5));
    }

    @Test
    void softColourLinesUpEvenAndOddColumnColours() {
        // Purple on columns 2 and 4, then green on the same row of another picture on 3 and 5.
        for (int bytes : new int[] {0x14, 0x28}) {
            HiRes.decodeColour(bus(bytes), pixels);

            HiRes.softenColour(pixels);

            HiResColour colour = bytes == 0x14 ? PURPLE : GREEN;
            assertEquals(List.of(BLACK, BLACK, colour, colour, colour, colour, BLACK),
                    List.of(Arrays.copyOf(pixels, 7)));
        }
    }

    @Test
    void softColourLeavesWhiteAlone() {
        HiRes.decodeColour(bus(0x0E), pixels);

        HiRes.softenColour(pixels);

        assertEquals(List.of(BLACK, WHITE, WHITE, WHITE, BLACK),
                List.of(Arrays.copyOf(pixels, 5)));
    }

    /** The ROM's own block colours decode as the manual names them. */
    @Test
    void basicsLowResolutionColoursComeOutAsNamed() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        BasicConsole console = new BasicConsole(rom.get());
        assertTrue(console.machine.bus().switches().monochrome(), "starts in black and white");

        console.paste("GR");
        assertFalse(console.machine.bus().switches().monochrome(), "GR turns colour on");
        List<HiResColour> expected = List.of(GREEN, PURPLE, WHITE, ORANGE, BLUE, PURPLE);
        int[] colours = {1, 2, 3, 5, 6, 8};
        for (int i = 0; i < colours.length; i++) {
            console.paste("COLOR=" + colours[i] + ":HLIN 0,39 AT 10");
            HiRes.decodeColour(console.machine.bus(), pixels);
            // Block row 10 covers lines 40 to 43; look at a stretch well inside the line.
            int row = 41 * HiRes.WIDTH;
            for (int x = 20; x < 260; x++) {
                assertEquals(expected.get(i), pixels[row + x], "COLOR=" + colours[i] + " at " + x);
            }
        }

        console.paste("TEXT");
        assertTrue(console.machine.bus().switches().monochrome(), "TEXT turns it off");
        console.paste("HGR");
        console.machine.reset();
        console.machine.run(2L * Mpf2Machine.CLOCK_HZ);
        assertTrue(console.machine.bus().switches().monochrome(), "Reset returns to black and white");
    }
}
