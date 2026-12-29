package net.tilialacus.mpf2.app;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import net.tilialacus.mpf2.core.HiRes;
import net.tilialacus.mpf2.core.HiResColour;
import net.tilialacus.mpf2.core.Mpf2Bus;

/** Turns the machine's video memory into an image, in colour when the machine asks for it. */
final class FrameRenderer {

    static final int FOREGROUND = 0xFFFFFF;
    static final int BACKGROUND = 0x000000;

    private final boolean[] pixels = new boolean[HiRes.WIDTH * HiRes.HEIGHT];
    private final HiResColour[] colours = new HiResColour[HiRes.WIDTH * HiRes.HEIGHT];
    private final BufferedImage image =
            new BufferedImage(HiRes.WIDTH, HiRes.HEIGHT, BufferedImage.TYPE_INT_RGB);
    private boolean monochromeMonitor;

    /** As with a black and white monitor plugged in: the machine's colour switch has no effect. */
    void setMonochromeMonitor(boolean monochrome) {
        monochromeMonitor = monochrome;
    }

    /** Redraws and returns the image, which is reused between calls. */
    BufferedImage render(Mpf2Bus bus) {
        int[] rgb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        if (monochromeMonitor || bus.switches().monochrome()) {
            HiRes.decode(bus, pixels);
            for (int i = 0; i < pixels.length; i++) {
                rgb[i] = pixels[i] ? FOREGROUND : BACKGROUND;
            }
        } else {
            HiRes.decodeColour(bus, colours);
            for (int i = 0; i < colours.length; i++) {
                rgb[i] = rgb(colours[i]);
            }
        }
        return image;
    }

    /** Approximate: the manual notes that the shades vary from one television to the next. */
    static int rgb(HiResColour colour) {
        return switch (colour) {
            case BLACK -> BACKGROUND;
            case PURPLE -> 0xDD44EE;
            case GREEN -> 0x22DD44;
            case BLUE -> 0x2299FF;
            case ORANGE -> 0xFF7722;
            case WHITE -> FOREGROUND;
        };
    }
}
