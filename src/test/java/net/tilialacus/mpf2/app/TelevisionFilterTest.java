package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;

import net.tilialacus.mpf2.core.HiResColour;
import org.junit.jupiter.api.Test;

class TelevisionFilterTest {

    private static int[] line(int colour, int from, int to) {
        int[] line = new int[20];
        Arrays.fill(line, from, to, colour);
        TelevisionFilter.apply(line, line.length);
        return line;
    }

    @Test
    void theInsideOfAnAreaKeepsItsColour() {
        for (HiResColour colour : HiResColour.values()) {
            int rgb = FrameRenderer.rgb(colour);

            assertEquals(rgb, line(rgb, 4, 16)[10], colour.name());
        }
    }

    @Test
    void whiteStaysColourlessAtItsEdges() {
        for (int pixel : line(0xFFFFFF, 5, 9)) {
            assertEquals(pixel >> 16, pixel & 0xFF);
            assertEquals(pixel >> 8 & 0xFF, pixel & 0xFF);
        }
    }

    @Test
    void colourSpreadsSidewaysAndFadesOut() {
        int[] line = line(FrameRenderer.rgb(HiResColour.PURPLE), 8, 12);

        assertTrue(line[7] != 0 && line[7] != line[9], "a soft edge");
        assertEquals(0, line[2]);
    }
}
