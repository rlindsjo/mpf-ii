package net.tilialacus.mpf2.app;

/**
 * Blurs a picture sideways the way a colour television does: brightness a
 * little, colour a lot, since the signal carries colour with far less detail.
 */
final class TelevisionFilter {

    private static final int[] BRIGHTNESS = {1, 6, 1};
    private static final int[] COLOUR = {1, 2, 3, 2, 1};

    private TelevisionFilter() {
    }

    /** Filters each line of {@code width} RGB pixels in place. */
    static void apply(int[] rgb, int width) {
        float[] luma = new float[width];
        float[][] chroma = new float[3][width];
        for (int start = 0; start < rgb.length; start += width) {
            for (int x = 0; x < width; x++) {
                int pixel = rgb[start + x];
                int red = pixel >> 16 & 0xFF;
                int green = pixel >> 8 & 0xFF;
                int blue = pixel & 0xFF;
                luma[x] = 0.299f * red + 0.587f * green + 0.114f * blue;
                chroma[0][x] = red - luma[x];
                chroma[1][x] = green - luma[x];
                chroma[2][x] = blue - luma[x];
            }
            for (int x = 0; x < width; x++) {
                float brightness = blurred(luma, x, BRIGHTNESS);
                rgb[start + x] = channel(brightness + blurred(chroma[0], x, COLOUR)) << 16
                        | channel(brightness + blurred(chroma[1], x, COLOUR)) << 8
                        | channel(brightness + blurred(chroma[2], x, COLOUR));
            }
        }
    }

    /** A weighted average around {@code x}; beyond the edges the line is black. */
    private static float blurred(float[] line, int x, int[] weights) {
        float sum = 0;
        int total = 0;
        for (int i = 0; i < weights.length; i++) {
            int at = x + i - weights.length / 2;
            sum += at >= 0 && at < line.length ? weights[i] * line[at] : 0;
            total += weights[i];
        }
        return sum / total;
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }
}
