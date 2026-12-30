package net.tilialacus.mpf2.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * The sound of a cassette, reduced to what the machine's one input bit sees: the
 * moments the signal changes sign, counted in processor cycles.
 */
public final class TapeRecording {

    /** Swings smaller than this part of the loudest are noise, not signal. */
    private static final double NOISE = 0.05;

    private final long[] changes;

    private TapeRecording(long[] changes) {
        this.changes = changes;
    }

    /** Reads an audio file, such as a WAV. Of several channels the first is used. */
    public static TapeRecording read(Path file) throws IOException {
        try (AudioInputStream audio = AudioSystem.getAudioInputStream(file.toFile())) {
            AudioFormat format = audio.getFormat();
            return of(samples(audio.readAllBytes(), format), format.getSampleRate());
        } catch (UnsupportedAudioFileException e) {
            throw new IOException("Not an audio file that can be read: " + file, e);
        }
    }

    private static double[] samples(byte[] bytes, AudioFormat format) throws IOException {
        int size = format.getSampleSizeInBits() / 8;
        boolean signed = format.getEncoding() == AudioFormat.Encoding.PCM_SIGNED;
        if (!signed && format.getEncoding() != AudioFormat.Encoding.PCM_UNSIGNED || size < 1 || size > 3) {
            throw new IOException("Only plain 8, 16 or 24 bit audio can be read, not " + format);
        }
        double[] samples = new double[bytes.length / format.getFrameSize()];
        for (int i = 0; i < samples.length; i++) {
            int frame = i * format.getFrameSize();
            int value = 0;
            for (int b = 0; b < size; b++) {
                int from = format.isBigEndian() ? size - 1 - b : b;
                value |= (bytes[frame + from] & 0xFF) << 8 * b;
            }
            int half = 1 << 8 * size - 1;
            samples[i] = signed ? (value ^ half) - half : value - half;
        }
        return samples;
    }

    private static TapeRecording of(double[] samples, double rate) {
        double mean = Arrays.stream(samples).average().orElse(0);
        double loudest = Arrays.stream(samples).map(s -> Math.abs(s - mean)).max().orElse(0);
        double threshold = loudest * NOISE;
        double cyclesPerSample = Mpf2Machine.CLOCK_HZ / rate;

        long[] changes = new long[samples.length];
        int count = 0;
        boolean high = false;
        double previous = 0;
        for (int i = 0; i < samples.length; i++) {
            double value = samples[i] - mean;
            if (high ? value < -threshold : value > threshold) {
                high = !high;
                // Where between the two samples it passed the threshold.
                double passed = high ? threshold : -threshold;
                double part = value == previous ? 0 : (value - passed) / (value - previous);
                changes[count++] = Math.round((i - Math.min(1, Math.max(0, part))) * cyclesPerSample);
            }
            previous = value;
        }
        return new TapeRecording(Arrays.copyOf(changes, count));
    }

    /** The signal this many cycles into the recording. */
    boolean high(long cycle) {
        int found = Arrays.binarySearch(changes, cycle);
        int passed = found >= 0 ? found + 1 : -found - 1;
        return (passed & 1) != 0;
    }
}
