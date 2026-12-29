package net.tilialacus.mpf2.app;

import java.util.List;

import net.tilialacus.mpf2.core.TapeContents.Entry;

/** The text of the tape contents list. */
final class TapeListing {

    private TapeListing() {
    }

    static String of(List<Entry> entries) {
        if (entries.isEmpty()) {
            return "The tape is empty.";
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            String title = switch (entry.kind()) {
                case NAMED -> entry.name().isEmpty() ? "(no name)" : entry.name();
                case APPLE_BASIC -> "(BASIC, Apple II format)";
                case DATA -> "(data)";
            };
            text.append("%d. %s - %d bytes%n".formatted(i + 1, title, entry.bytes()));
        }
        return text.toString();
    }
}
