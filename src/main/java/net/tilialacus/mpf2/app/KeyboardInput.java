package net.tilialacus.mpf2.app;

import java.awt.event.KeyEvent;
import java.util.Set;

import net.tilialacus.mpf2.core.CharacterKeys;
import net.tilialacus.mpf2.core.Key;
import net.tilialacus.mpf2.core.Keystrokes;

/**
 * Translates host key events. Printable keys follow the character the host's
 * layout produces, so they are only known once the "typed" event arrives.
 */
final class KeyboardInput {

    /** Source for characters that arrive with no key held down. */
    private static final int NO_KEY = KeyEvent.VK_UNDEFINED;

    private final Keystrokes keystrokes;
    /** The key pressed last, waiting for the character it types. */
    private int pending = NO_KEY;

    KeyboardInput(Keystrokes keystrokes) {
        this.keystrokes = keystrokes;
    }

    void keyPressed(int code, boolean ctrl) {
        pending = NO_KEY;
        Key special = special(code);
        if (special != null) {
            keystrokes.press(code, Set.of(special));
        } else if (ctrl && code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) {
            Key letter = Key.valueOf(String.valueOf((char) code));
            keystrokes.press(code, Set.of(Key.CONTROL, letter));
        } else {
            pending = code;
        }
    }

    void keyTyped(char character) {
        CharacterKeys.of(character).ifPresent(keys -> {
            keystrokes.press(pending, keys);
            if (pending == NO_KEY) {
                keystrokes.release(NO_KEY);
            }
            pending = NO_KEY;
        });
    }

    void keyReleased(int code) {
        if (code == pending) {
            pending = NO_KEY;
        }
        keystrokes.release(code);
    }

    /** For when the window loses focus and release events would be missed. */
    void focusLost() {
        pending = NO_KEY;
        keystrokes.releaseAll();
    }

    private static Key special(int code) {
        return switch (code) {
            case KeyEvent.VK_ENTER -> Key.RETURN;
            case KeyEvent.VK_LEFT, KeyEvent.VK_BACK_SPACE -> Key.LEFT;
            case KeyEvent.VK_RIGHT -> Key.RIGHT;
            case KeyEvent.VK_UP -> Key.UP;
            case KeyEvent.VK_DOWN -> Key.DOWN;
            default -> null;
        };
    }
}
