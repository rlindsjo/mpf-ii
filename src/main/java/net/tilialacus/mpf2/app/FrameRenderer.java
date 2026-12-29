package net.tilialacus.mpf2.app;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import net.tilialacus.mpf2.core.HiRes;
import net.tilialacus.mpf2.core.Mpf2Bus;

/** Turns the machine's video memory into a monochrome image. */
final class FrameRenderer {

    static final int FOREGROUND = 0xFFFFFF;
    static final int BACKGROUND = 0x000000;

    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
    private final BufferedImage image =
            new BufferedImage(HiRes.WIDTH, HiRes.HEIGHT, BufferedImage.TYPE_INT_RGB);

    /** Redraws and returns the image, which is reused between calls. */
    BufferedImage render(Mpf2Bus bus) {
        HiRes.decode(bus, pixels);
        int[] rgb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < pixels.length; i++) {
            rgb[i] = pixels[i] ? FOREGROUND : BACKGROUND;
        }
        return image;
    }
}
