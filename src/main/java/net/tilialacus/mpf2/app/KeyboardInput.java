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

    void keyPressed(int code, boolean ctrl, boolean shift) {
        pending = NO_KEY;
        Key special = special(code);
        Key keyword = ctrl && shift ? keywordKey(code) : null;
        if (keyword != null) {
            keystrokes.press(code, Set.of(Key.SHIFT, Key.CONTROL, keyword));
        } else if (special != null) {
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

    /**
     * The key that, with Shift and Ctrl, types a BASIC keyword. These go by the
     * host key, not its character, which Ctrl hides.
     */
    private static Key keywordKey(int code) {
        if (code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) {
            return Key.valueOf(String.valueOf((char) code));
        }
        if (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9) {
            return Key.valueOf("DIGIT_" + (char) code);
        }
        // The second choice for PEEK and POKE is what a Swedish layout has there.
        if (code == KeyEvent.VK_SEMICOLON || code == KeyEvent.VK_COLON
                || code == KeyEvent.getExtendedKeyCodeForChar('\u00F6')) {
            return Key.COLON;
        }
        return switch (code) {
            case KeyEvent.VK_SPACE -> Key.SPACE;
            case KeyEvent.VK_COMMA -> Key.COMMA;
            case KeyEvent.VK_PERIOD -> Key.PERIOD;
            case KeyEvent.VK_SLASH, KeyEvent.VK_MINUS -> Key.SLASH;
            default -> special(code);
        };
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
