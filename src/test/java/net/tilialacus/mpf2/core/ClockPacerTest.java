package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class ClockPacerTest {

    @Test
    void unevenTicksAddUpToTheClockRate() {
        ClockPacer pacer = new ClockPacer(0);
        long cycles = 0;
        for (long now = 16_000_000; now <= 1_000_000_000; now += 16_000_000) {
            cycles += pacer.cyclesUntil(now);
        }
        cycles += pacer.cyclesUntil(1_000_000_000);

        assertEquals(Mpf2Machine.CLOCK_HZ, cycles);
    }

    @Test
    void longPausesAreNotCaughtUp() {
        ClockPacer pacer = new ClockPacer(0);

        assertEquals(Mpf2Machine.CLOCK_HZ / 10, pacer.cyclesUntil(5_000_000_000L));
    }
}
