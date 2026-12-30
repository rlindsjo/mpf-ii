package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.Optional;

import org.junit.jupiter.api.Test;

class SpeakerTest {

    private static final int RATE = 44_100;

    /** Times the signal goes from below zero to above, clear of noise. */
    private static int cycles(short[] samples) {
        int found = 0;
        boolean high = false;
        for (short sample : samples) {
            if (!high && sample > 1000) {
                high = true;
                found++;
            } else if (high && sample < -1000) {
                high = false;
            }
        }
        return found;
    }

    @Test
    void flipsBecomeATone() {
        Speaker speaker = new Speaker(RATE);
        // A flip each 511 cycles is a period of 1022: 1000 Hz.
        for (long cycle = 0; cycle < Mpf2Machine.CLOCK_HZ; cycle += 511) {
            speaker.flip(cycle);
        }
        short[] samples = speaker.samples(Mpf2Machine.CLOCK_HZ);

        assertEquals(RATE, samples.length, 1);
        assertEquals(1000, cycles(samples), 2);
    }

    @Test
    void takingItInPiecesGivesTheSameSamples() {
        Speaker whole = new Speaker(RATE);
        Speaker pieces = new Speaker(RATE);
        for (long cycle = 0; cycle < 100_000; cycle += 137) {
            whole.flip(cycle);
            pieces.flip(cycle);
        }
        short[] expected = whole.samples(100_000);
        StringBuilder got = new StringBuilder();
        for (long now = 1000; now <= 100_000; now += 1000) {
            for (short sample : pieces.samples(now)) {
                got.append(sample).append(' ');
            }
        }

        StringBuilder wanted = new StringBuilder();
        for (short sample : expected) {
            wanted.append(sample).append(' ');
        }
        assertEquals(wanted.toString(), got.toString());
    }

    @Test
    void aBitLeftHighFadesToSilence() {
        Speaker speaker = new Speaker(RATE);
        speaker.flip(0);

        short[] samples = speaker.samples(Mpf2Machine.CLOCK_HZ);

        assertTrue(samples[0] > 1000);
        assertEquals(0, samples[samples.length - 1]);
    }

    @Test
    void theRomsBellSounds() {
        Optional<SystemRom> rom = SystemRom.fromClasspath();
        assumeTrue(rom.isPresent(), "system ROM is not available");
        BasicConsole console = new BasicConsole(rom.get());
        console.machine.connectSpeaker(new Speaker(RATE));

        console.paste("PRINT 1");
        assertEquals(0, cycles(console.machine.sound()), "typing is silent");

        console.paste("PRINT CHR$(7)");
        int heard = cycles(console.machine.sound());
        assertTrue(heard > 50 && heard < 300, "cycles of the bell: " + heard);
    }
}
