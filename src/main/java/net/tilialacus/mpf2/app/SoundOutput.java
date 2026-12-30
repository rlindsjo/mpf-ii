package net.tilialacus.mpf2.app;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;

/**
 * Plays samples as they are made. A little is kept waiting, to cover for frames
 * that come late; what would make the sound lag further is dropped.
 */
final class SoundOutput {

    static final int SAMPLE_RATE = 44_100;
    private static final int FRAME = 2;
    private static final int CUSHION = SAMPLE_RATE / 20 * FRAME;   // 50 ms
    private static final int MOST = SAMPLE_RATE / 8 * FRAME;       // 125 ms

    private final SourceDataLine line;

    private SoundOutput(SourceDataLine line) {
        this.line = line;
    }

    /** Without a sound device there is simply no sound. */
    static SoundOutput open() {
        try {
            AudioFormat format = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
            SourceDataLine line = AudioSystem.getSourceDataLine(format);
            line.open(format, SAMPLE_RATE / 4 * FRAME);
            line.start();
            return new SoundOutput(line);
        } catch (LineUnavailableException | IllegalArgumentException e) {
            System.err.println("mpf-ii: no sound: " + e.getMessage());
            return new SoundOutput(null);
        }
    }

    /** Never waits: this is called where the screen is drawn. */
    void play(short[] samples) {
        if (line == null || samples.length == 0) {
            return;
        }
        int waiting = line.getBufferSize() - line.available();
        if (waiting == 0) {
            line.write(new byte[CUSHION], 0, CUSHION);
            waiting = CUSHION;
        }
        int length = Math.min(samples.length * FRAME, Math.max(0, MOST - waiting));
        byte[] bytes = new byte[length];
        for (int i = 0; i < length / FRAME; i++) {
            bytes[i * FRAME] = (byte) samples[i];
            bytes[i * FRAME + 1] = (byte) (samples[i] >> 8);
        }
        line.write(bytes, 0, Math.min(length, line.available()) / FRAME * FRAME);
    }

    void close() {
        if (line != null) {
            line.close();
        }
    }
}
