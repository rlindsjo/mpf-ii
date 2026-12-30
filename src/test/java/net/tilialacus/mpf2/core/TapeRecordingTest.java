package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;

import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The ROM reading audio made to the Apple II cassette format: a 770 Hz leader, a
 * short sync cycle, a cycle of 2000 Hz for each 0 and 1000 Hz for each 1, and a
 * last byte which is $FF exclusive-ORed with all the others.
 */
class TapeRecordingTest {

    @TempDir
    Path folder;

    /** An audio file being put together, a half cycle at a time. */
    private final class Sound {
        private final int rate;
        private final double[] samples;
        private int count;
        private double time;
        private int sign = 1;

        Sound(int rate) {
            this.rate = rate;
            samples = new double[rate * 60];
        }

        private void fill(double microseconds, double value) {
            time += microseconds / 1_000_000;
            while (count < time * rate) {
                samples[count++] = value;
            }
        }

        private void half(double microseconds) {
            fill(microseconds, sign);
            sign = -sign;
        }

        Sound record(byte... data) {
            fill(500_000, 0);
            for (int i = 0; i < 7000; i++) {
                half(650);
            }
            half(200);
            half(250);
            int sum = 0xFF;
            for (byte value : data) {
                sum ^= value;
                octet(value);
            }
            octet((byte) sum);
            half(200);
            return this;
        }

        private void octet(byte value) {
            for (int bit = 7; bit >= 0; bit--) {
                double length = (value >> bit & 1) != 0 ? 500 : 250;
                half(length);
                half(length);
            }
        }

        /** Sixteen bits, one channel. */
        Path save() throws IOException {
            byte[] bytes = new byte[count * 2];
            for (int i = 0; i < count; i++) {
                int value = (int) (samples[i] * 12000);
                bytes[i * 2] = (byte) value;
                bytes[i * 2 + 1] = (byte) (value >> 8);
            }
            return write(bytes, new AudioFormat(rate, 16, 1, true, false));
        }

        /** Eight bits, two channels, upside down, quiet and off centre. */
        Path saveRough() throws IOException {
            byte[] bytes = new byte[count * 2];
            for (int i = 0; i < count; i++) {
                bytes[i * 2] = (byte) (150 - samples[i] * 30);
                bytes[i * 2 + 1] = (byte) 128;
            }
            return write(bytes, new AudioFormat(rate, 8, 2, false, false));
        }

        private Path write(byte[] bytes, AudioFormat format) throws IOException {
            Path file = folder.resolve("tape.wav");
            AudioSystem.write(new AudioInputStream(new ByteArrayInputStream(bytes), format,
                    bytes.length / format.getFrameSize()), AudioFileFormat.Type.WAVE, file.toFile());
            return file;
        }
    }

    private static BasicConsole console(Path wav) throws IOException {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        BasicConsole console = new BasicConsole(rom.get());
        console.machine.insertRecording(TapeRecording.read(wav));
        return console;
    }

    /** As Applesoft saves it: the length less one and $55, then the program. */
    private Path program() throws IOException {
        // 10 PRINT "FROM TAPE";6*7
        byte[] line = {0x16, 0x08, 10, 0, (byte) 0xBA, '"', 'F', 'R', 'O', 'M', ' ', 'T', 'A', 'P', 'E', '"', ';',
                       '6', (byte) 0xCA, '7', 0, 0, 0};
        return new Sound(44_100)
                .record((byte) (line.length - 1), (byte) 0, (byte) 0x55)
                .record(line)
                .save();
    }

    @Test
    void loadALoadsAnApplesoftProgramAndTypingAfterwardsStillWorks() throws IOException {
        BasicConsole console = console(program());

        console.paste("LOAD A");
        String listed = console.paste("LIST");
        String ran = console.paste("RUN");

        assertTrue(listed.contains("FROM TAPE"), listed);
        assertTrue(ran.contains("FROM TAPE42"), ran);
    }

    @Test
    void theMonitorReadsRawBytesAlsoFromRoughAudio() throws IOException {
        byte[] data = new byte[256];
        for (int i = 0; i < data.length; i++) {
            data[i] = (byte) i;
        }
        BasicConsole console = console(new Sound(22_050).record(data).saveRough());

        console.paste("CALL -159");
        String said = console.paste("4000.40FFRA");

        byte[] read = new byte[256];
        for (int i = 0; i < 256; i++) {
            read[i] = (byte) console.machine.bus().read(0x4000 + i);
        }
        assertArrayEquals(data, read, said);
        assertTrue(!said.contains("ERR"), said);
    }

    @Test
    void aWrongLengthIsAnError() throws IOException {
        BasicConsole console = console(new Sound(44_100).record(new byte[] {1, 2, 3, 4}).save());

        console.paste("CALL -159");
        String said = console.paste("4000.4001RA");

        assertTrue(said.contains("ERR"), said);
    }
}
