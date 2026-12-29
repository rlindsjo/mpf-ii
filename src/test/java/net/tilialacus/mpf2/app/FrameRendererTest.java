package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;

import net.tilialacus.mpf2.core.Mpf2Bus;
import net.tilialacus.mpf2.core.SystemRom;
import org.junit.jupiter.api.Test;

class FrameRendererTest {

    private final Mpf2Bus bus = new Mpf2Bus(new SystemRom(new byte[SystemRom.SIZE]));
    private final FrameRenderer renderer = new FrameRenderer();

    @Test
    void drawsSetPixelsInTheForegroundColour() {
        bus.write(0x2000, 0x02);

        BufferedImage image = renderer.render(bus);

        assertEquals(FrameRenderer.BACKGROUND, image.getRGB(0, 0) & 0xFFFFFF);
        assertEquals(FrameRenderer.FOREGROUND, image.getRGB(1, 0) & 0xFFFFFF);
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
