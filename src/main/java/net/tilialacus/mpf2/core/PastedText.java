package net.tilialacus.mpf2.core;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Text turned into keystrokes. Text of several lines gets a final Return, so the
 * last line is entered too.
 *
 * @param strokes the keys to press, in order
 * @param skipped the characters the machine cannot type
 */
public record PastedText(List<Set<Key>> strokes, Set<String> skipped) {

    public static PastedText of(String text) {
        String plain = plain(text);
        if (plain.indexOf('\n') >= 0 && !plain.endsWith("\n")) {
            plain += "\n";
        }
        List<Set<Key>> strokes = new ArrayList<>();
        Set<String> skipped = new LinkedHashSet<>();
        plain.codePoints().forEach(c -> {
            Optional<Set<Key>> keys = c == '\n' ? Optional.of(Set.of(Key.RETURN))
                    : c <= 0xFFFF ? CharacterKeys.of((char) c) : Optional.empty();
            keys.ifPresentOrElse(strokes::add, () -> skipped.add(Character.toString(c)));
        });
        return new PastedText(List.copyOf(strokes), skipped);
    }

    /** Undoes what editors and web pages often do to program listings. */
    private static String plain(String text) {
        return text.replace("\r\n", "\n").replace('\r', '\n')
                .replace('\t', ' ').replace('\u00A0', ' ')
                .replace('\u201C', '"').replace('\u201D', '"')
                .replace('\u2018', '\'').replace('\u2019', '\'')
                .replace('\u2013', '-').replace('\u2212', '-');
    }
}
