package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;

import net.tilialacus.mpf2.core.TapeContents.Entry;
import net.tilialacus.mpf2.core.TapeContents.Kind;
import org.junit.jupiter.api.Test;

class TapeListingTest {

    @Test
    void numbersTheEntries() {
        List<Entry> entries = List.of(new Entry(Kind.NAMED, "HELLO", 23),
                new Entry(Kind.NAMED, "", 5), new Entry(Kind.APPLE_BASIC, "", 7));

        assertEquals(List.of("1. HELLO - 23 bytes", "2. (no name) - 5 bytes",
                "3. (BASIC, Apple II format) - 7 bytes"),
                TapeListing.of(entries).lines().toList());
    }

    @Test
    void saysWhenThereIsNothing() {
        assertEquals("The tape is empty.", TapeListing.of(List.of()));
    }
}
