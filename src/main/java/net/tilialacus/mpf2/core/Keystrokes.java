package net.tilialacus.mpf2.core;

import java.util.Set;

/** Where host key presses go. A source identifies the host key, so it can be released. */
public interface Keystrokes {

    void press(int source, Set<Key> keys);

    void release(int source);

    void releaseAll();
}
