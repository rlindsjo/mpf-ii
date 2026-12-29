package net.tilialacus.mpf2.core;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Which keys to hold on the MPF-II to get a character. */
public final class CharacterKeys {

    private static final Map<Character, Set<Key>> KEYS = new HashMap<>();

    static {
        for (char c = 'A'; c <= 'Z'; c++) {
            plain(c, Key.valueOf(String.valueOf(c)));
            // The machine has no lower case.
            plain(Character.toLowerCase(c), Key.valueOf(String.valueOf(c)));
        }
        for (char c = '0'; c <= '9'; c++) {
            plain(c, Key.valueOf("DIGIT_" + c));
        }
        plain(' ', Key.SPACE);
        plain(':', Key.COLON);
        plain(',', Key.COMMA);
        plain('.', Key.PERIOD);
        plain('?', Key.SLASH);

        shifted('!', Key.DIGIT_1);
        shifted('"', Key.DIGIT_2);
        shifted('#', Key.DIGIT_3);
        shifted('$', Key.DIGIT_4);
        shifted('%', Key.DIGIT_5);
        shifted('&', Key.DIGIT_6);
        shifted('\'', Key.DIGIT_7);
        shifted('(', Key.DIGIT_8);
        shifted(')', Key.DIGIT_9);
        shifted('*', Key.DIGIT_0);
        shifted('-', Key.I);
        shifted('=', Key.O);
        shifted('+', Key.P);
        shifted('^', Key.K);
        shifted('@', Key.L);
        shifted(';', Key.COLON);
        shifted('<', Key.COMMA);
        shifted('>', Key.PERIOD);
        shifted('/', Key.SLASH);
    }

    private CharacterKeys() {
    }

    /** Empty for characters the machine cannot type. */
    public static Optional<Set<Key>> of(char character) {
        return Optional.ofNullable(KEYS.get(character));
    }

    private static void plain(char character, Key key) {
        KEYS.put(character, Set.of(key));
    }

    private static void shifted(char character, Key key) {
        KEYS.put(character, Set.of(Key.SHIFT, key));
    }
}
