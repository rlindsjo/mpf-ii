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
        input.keyPressed(KeyEvent.VK_2, false);
        input.keyTyped('"');
        input.keyReleased(KeyEvent.VK_2);

        assertEquals(List.of("press 50 [SHIFT, DIGIT_2]", "release 50"), log);
    }

    @Test
    void backspaceIsTheLeftArrowAndIgnoresItsTypedCharacter() {
        input.keyPressed(KeyEvent.VK_BACK_SPACE, false);
        input.keyTyped('\b');

        assertEquals(List.of("press 8 [LEFT]"), log);
    }

    @Test
    void ctrlLettersUseTheControlKey() {
        input.keyPressed(KeyEvent.VK_C, true);
        input.keyTyped('\u0003');

        assertEquals(List.of("press 67 [C, CONTROL]"), log);
    }

    @Test
    void aCharacterWithNoKeyHeldIsTappedAtOnce() {
        input.keyPressed(KeyEvent.VK_SPACE, false);
        input.keyReleased(KeyEvent.VK_SPACE);
        log.clear();

        input.keyTyped('^');

        assertEquals(List.of("press 0 [SHIFT, K]", "release 0"), log);
    }

    @Test
    void losingFocusReleasesEverything() {
        input.focusLost();

        assertEquals(List.of("release all"), log);
    }
}
