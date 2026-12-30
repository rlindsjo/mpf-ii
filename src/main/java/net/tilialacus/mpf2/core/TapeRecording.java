package net.tilialacus.mpf2.core;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * The sound of a cassette in an audio file. For reading it is reduced to what
 * the machine's one input bit sees: the moments the signal changes sign, counted
 * in processor cycles. What is recorded is added to the end of the file, in the
 * file's own format; what was there stays as it was.
 */
public final class TapeRecording {

    /** Swings smaller than this part of the loudest are noise, not signal. */
    private static final double NOISE = 0.05;
    /** What a new recording is made as. */
    private static final AudioFormat BLANK = new AudioFormat(44_100, 16, 1, true, false);
    /** How loud to record, as a part of full scale. */
    private static final double LOUDNESS = 0.6;
    /** Silence before each recording, and how long the signal rests after it. */
    private static final double LEAD_SECONDS = 0.5;
    private static final double TAIL_SECONDS = 0.1;

    private final Path file;
    private final AudioFormat format;
    private byte[] audio;
    private long[] changes;

    private TapeRecording(Path file, AudioFormat format, byte[] audio) throws IOException {
        this.file = file;
        this.format = format;
        this.audio = audio;
        changes = changes(samples(audio, format), format.getSampleRate());
    }

    /**
     * Opens an audio file, such as a WAV; of several channels the first is used.
     * A file that is not there is a blank cassette, made by the first recording.
     */
    public static TapeRecording open(Path file) throws IOException {
        if (Files.notExists(file)) {
            return new TapeRecording(file, BLANK, new byte[0]);
        }
        try (AudioInputStream stream = AudioSystem.getAudioInputStream(file.toFile())) {
            return new TapeRecording(file, stream.getFormat(), stream.readAllBytes());
        } catch (UnsupportedAudioFileException e) {
            throw new IOException("Not an audio file that can be read: " + file, e);
        }
    }

    /**
     * Adds a signal to the end and writes the file. {@code flips} are the cycles,
     * counted from the start of the signal, at which the output changed.
     */
    void record(long[] flips, int count) {
        if (count == 0) {
            return;
        }
        double perCycle = format.getSampleRate() / Mpf2Machine.CLOCK_HZ;
        int lead = (int) (LEAD_SECONDS * format.getSampleRate());
        int tail = (int) (TAIL_SECONDS * format.getSampleRate());
        int last = lead + (int) Math.round((flips[count - 1] - flips[0]) * perCycle);
        double[] added = new double[last + tail + lead];
        int next = 0;
        double level = 0;
        for (int i = lead; i < last + tail; i++) {
            while (next < count && i >= lead + Math.round((flips[next] - flips[0]) * perCycle)) {
                level = next++ % 2 == 0 ? LOUDNESS : -LOUDNESS;
            }
            added[i] = level;
        }
        byte[] encoded = encode(added, format);
        byte[] joined = Arrays.copyOf(audio, audio.length + encoded.length);
        System.arraycopy(encoded, 0, joined, audio.length, encoded.length);
        try {
            write(joined);
            changes = changes(samples(joined, format), format.getSampleRate());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        audio = joined;
    }

    /** Replaces the file in one step, so that a failure leaves the old one. */
    private void write(byte[] bytes) throws IOException {
        Path temporary = Files.createTempFile(file.toAbsolutePath().getParent(), "tape", ".tmp");
        try {
            AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(bytes), format,
                    bytes.length / format.getFrameSize()), AudioFileFormat.Type.WAVE, temporary.toFile());
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }

    /** The samples, each from -1 to 1, as bytes of the format, the same in every channel. */
    private static byte[] encode(double[] samples, AudioFormat format) {
        int size = format.getSampleSizeInBits() / 8;
        boolean signed = format.getEncoding() == AudioFormat.Encoding.PCM_SIGNED;
        int half = 1 << 8 * size - 1;
        byte[] bytes = new byte[samples.length * format.getFrameSize()];
        for (int i = 0; i < samples.length; i++) {
            int value = (int) (samples[i] * (half - 1));
            if (!signed) {
                value += half;
            }
            for (int channel = 0; channel < format.getChannels(); channel++) {
                int at = i * format.getFrameSize() + channel * size;
                for (int b = 0; b < size; b++) {
                    bytes[at + (format.isBigEndian() ? size - 1 - b : b)] = (byte) (value >> 8 * b);
                }
            }
        }
        return bytes;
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

    private static long[] changes(double[] samples, double rate) {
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
        return Arrays.copyOf(changes, count);
    }

    /** The signal this many cycles into the recording. */
    boolean high(long cycle) {
        int found = Arrays.binarySearch(changes, cycle);
        int passed = found >= 0 ? found + 1 : -found - 1;
        return (passed & 1) != 0;
    }
}
