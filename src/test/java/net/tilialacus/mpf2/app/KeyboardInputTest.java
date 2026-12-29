package net.tilialacus.mpf2.app;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import net.tilialacus.mpf2.core.Key;
import net.tilialacus.mpf2.core.Keystrokes;
import org.junit.jupiter.api.Test;

class KeyboardInputTest {

    private final List<String> log = new ArrayList<>();
    private final KeyboardInput input = new KeyboardInput(new Keystrokes() {
        @Override
        public void press(int source, Set<Key> keys) {
            log.add("press " + source + " " + new TreeSet<>(keys));
        }

        @Override
        public void release(int source) {
            log.add("release " + source);
        }

        @Override
        public void releaseAll() {
            log.add("release all");
        }
    });

    @Test
    void printableKeysFollowTheTypedCharacter() {
        input.keyPressed(KeyEvent.VK_2, false, false);
        input.keyTyped('"');
        input.keyReleased(KeyEvent.VK_2);

        assertEquals(List.of("press 50 [SHIFT, DIGIT_2]", "release 50"), log);
    }

    @Test
    void backspaceIsTheLeftArrowAndIgnoresItsTypedCharacter() {
        input.keyPressed(KeyEvent.VK_BACK_SPACE, false, false);
        input.keyTyped('\b');

        assertEquals(List.of("press 8 [LEFT]"), log);
    }

    @Test
    void ctrlLettersUseTheControlKey() {
        input.keyPressed(KeyEvent.VK_C, true, false);
        input.keyTyped('\u0003');

        assertEquals(List.of("press 67 [C, CONTROL]"), log);
    }

    @Test
    void aCharacterWithNoKeyHeldIsTappedAtOnce() {
        input.keyPressed(KeyEvent.VK_SPACE, false, false);
        input.keyReleased(KeyEvent.VK_SPACE);
        log.clear();

        input.keyTyped('^');

        assertEquals(List.of("press 0 [SHIFT, K]", "release 0"), log);
    }

    @Test
    void ctrlAndShiftTypeTheKeyword() {
        input.keyPressed(KeyEvent.VK_G, true, true);
        input.keyPressed(KeyEvent.VK_1, true, true);
        input.keyPressed(KeyEvent.VK_MINUS, true, true);
        input.keyPressed(KeyEvent.VK_UP, true, true);

        assertEquals(List.of("press 71 [SHIFT, G, CONTROL]", "press 49 [SHIFT, DIGIT_1, CONTROL]",
                "press 45 [SHIFT, SLASH, CONTROL]", "press 38 [SHIFT, UP, CONTROL]"), log);
    }

    @Test
    void losingFocusReleasesEverything() {
        input.focusLost();

        assertEquals(List.of("release all"), log);
    }
}
