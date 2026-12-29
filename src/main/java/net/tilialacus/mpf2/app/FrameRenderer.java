package net.tilialacus.mpf2.app;

import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;

import net.tilialacus.mpf2.core.Beam;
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
    private boolean persistence;
    private ColourStyle colourStyle = ColourStyle.SHARP;
    private final int[] fresh = new int[HiRes.WIDTH * HiRes.HEIGHT];

    /** As with a black and white monitor plugged in: the machine's colour switch has no effect. */
    void setMonochromeMonitor(boolean monochrome) {
        monochromeMonitor = monochrome;
    }

    /**
     * As on a television tube, where a dot fades instead of going out at once:
     * each frame it keeps half of what it showed. This smooths the flicker of
     * programs that erase and redraw.
     */
    void setPersistence(boolean on) {
        persistence = on;
    }

    void setColourStyle(ColourStyle style) {
        colourStyle = style;
    }

    /** Redraws from memory as it is now, and returns the image, which is reused between calls. */
    BufferedImage render(Mpf2Bus bus) {
        if (colour(bus)) {
            HiRes.decodeColour(bus, colours);
        } else {
            HiRes.decode(bus, pixels);
        }
        return paint(colour(bus));
    }

    /** Redraws what the beam last sent. */
    BufferedImage render(Beam beam) {
        if (colour(beam.bus())) {
            HiRes.decodeColour(beam.video(), colours);
        } else {
            HiRes.decode(beam.video(), pixels);
        }
        return paint(colour(beam.bus()));
    }

    private boolean colour(Mpf2Bus bus) {
        return !monochromeMonitor && !bus.switches().monochrome();
    }

    private BufferedImage paint(boolean colour) {
        if (colour && colourStyle == ColourStyle.SOFT) {
            HiRes.softenColour(colours);
        }
        for (int i = 0; i < fresh.length; i++) {
            fresh[i] = colour ? rgb(colours[i]) : pixels[i] ? FOREGROUND : BACKGROUND;
        }
        if (colour && colourStyle == ColourStyle.SMOOTH) {
            brightenLoneDots();
            TelevisionFilter.apply(fresh, HiRes.WIDTH);
        }
        int[] rgb = ((DataBufferInt) image.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < rgb.length; i++) {
            rgb[i] = persistence ? glow(fresh[i], rgb[i]) : fresh[i];
        }
        return image;
    }

    /**
     * A thin upright stroke is a column of dots with black on both sides, which
     * the blur would leave dim. They are made paler beforehand; areas of colour,
     * whose dots have colour beside them, keep their shade.
     */
    private void brightenLoneDots() {
        for (int i = 0; i < fresh.length; i++) {
            int x = i % HiRes.WIDTH;
            boolean alone = colours[i] != HiResColour.BLACK && colours[i] != HiResColour.WHITE
                    && (x == 0 || colours[i - 1] == HiResColour.BLACK)
                    && (x == HiRes.WIDTH - 1 || colours[i + 1] == HiResColour.BLACK);
            if (alone) {
                // Halfway to white.
                fresh[i] = ((fresh[i] >>> 1) & 0x7F7F7F) + 0x7F7F7F;
            }
        }
    }

    /** The brighter, channel by channel, of the new dot and half the old one. */
    private static int glow(int lit, int before) {
        int faded = (before >>> 1) & 0x7F7F7F;
        return Math.max(lit & 0xFF0000, faded & 0xFF0000)
                | Math.max(lit & 0x00FF00, faded & 0x00FF00)
                | Math.max(lit & 0x0000FF, faded & 0x0000FF);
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
