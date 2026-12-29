package net.tilialacus.mpf2.app;

import java.util.List;
import java.util.stream.IntStream;

import net.tilialacus.mpf2.core.TapeContents.Entry;

/** The text of the tape contents list. */
final class TapeListing {

    private TapeListing() {
    }

    static String of(List<Entry> entries) {
        return entries.isEmpty() ? "The tape is empty." : String.join("\n", lines(entries));
    }

    /** One line for each entry, numbered. */
    static List<String> lines(List<Entry> entries) {
        return IntStream.range(0, entries.size()).mapToObj(i -> line(i + 1, entries.get(i))).toList();
    }

    private static String line(int number, Entry entry) {
        String title = switch (entry.kind()) {
            case NAMED -> entry.name().isEmpty() ? "(no name)" : entry.name();
            case APPLE_BASIC -> "(BASIC, Apple II format)";
            case DATA -> "(data)";
        };
        return "%d. %s - %d bytes".formatted(number, title, entry.bytes());
    }
}
