package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;

import net.tilialacus.mpf2.core.HiResColour;
import net.tilialacus.mpf2.core.Mpf2Bus;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;

class FrameRendererTest {

    private final Mpf2Bus bus = new Mpf2Bus(new SystemRom(new byte[SystemRom.SIZE]));
    private final FrameRenderer renderer = new FrameRenderer();

    @Test
    void drawsSetPixelsInTheForegroundColour() {
        bus.write(0xC051, 0);
        bus.write(0x2000, 0x02);

        BufferedImage image = renderer.render(bus);

        assertEquals(FrameRenderer.BACKGROUND, image.getRGB(0, 0) & 0xFFFFFF);
        assertEquals(FrameRenderer.FOREGROUND, image.getRGB(1, 0) & 0xFFFFFF);
    }

    @Test
    void followsTheMachinesColourSwitch() {
        bus.write(0x2000, 0x02);

        bus.write(0xC050, 0);
        assertEquals(FrameRenderer.rgb(HiResColour.GREEN), renderer.render(bus).getRGB(1, 0) & 0xFFFFFF);

        bus.write(0xC051, 0);
        assertEquals(FrameRenderer.FOREGROUND, renderer.render(bus).getRGB(1, 0) & 0xFFFFFF);
    }

    @Test
    void aMonochromeMonitorIgnoresTheSwitch() {
        bus.write(0x2000, 0x02);
        bus.write(0xC050, 0);

        renderer.setMonochromeMonitor(true);

        assertEquals(FrameRenderer.FOREGROUND, renderer.render(bus).getRGB(1, 0) & 0xFFFFFF);
    }

    @Test
    void smoothColourKeepsAThinStrokeBright() {
        bus.write(0xC050, 0);
        bus.write(0x2000, 0x04); // one dot, in column 2
        int sharp = brightness(renderer.render(bus).getRGB(2, 0));

        renderer.setColourStyle(ColourStyle.SMOOTH);

        assertTrue(brightness(renderer.render(bus).getRGB(2, 0)) > sharp * 3 / 4);
    }

    private static int brightness(int rgb) {
        return (rgb >> 16 & 0xFF) + (rgb >> 8 & 0xFF) + (rgb & 0xFF);
    }

    @Test
    void aDotFadesOutWithPersistence() {
        bus.write(0xC051, 0);
        renderer.setPersistence(true);
        bus.write(0x2000, 0x01);
        renderer.render(bus);
        bus.write(0x2000, 0x00);

        assertEquals(0x7F7F7F, renderer.render(bus).getRGB(0, 0) & 0xFFFFFF);
        assertEquals(0x3F3F3F, renderer.render(bus).getRGB(0, 0) & 0xFFFFFF);
    }

    @Test
    void clearsPixelsThatAreNoLongerSet() {
        bus.write(0x2000, 0x01);
        renderer.render(bus);
        bus.write(0x2000, 0x00);

        BufferedImage image = renderer.render(bus);

        assertEquals(FrameRenderer.BACKGROUND, image.getRGB(0, 0) & 0xFFFFFF);
    }
}
