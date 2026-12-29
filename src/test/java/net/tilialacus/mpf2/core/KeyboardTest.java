package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KeyboardTest {

    private final Mpf2Bus bus = new Mpf2Bus(TestRoms.patterned());
    private final KeyboardMatrix keyboard = bus.keyboard();

    private int scan(int rowMask) {
        bus.write(0xC000, rowMask);
        return bus.read(0xC010);
    }

    @Test
    void readsAKeyOnlyWhenItsRowIsSelected() {
        keyboard.press(Key.A); // row 1, column 5

        assertEquals(0x20, scan(0x02));
        assertEquals(0x00, scan(0xFD));
    }

    @Test
    void combinesColumnsOfAllSelectedRows() {
        keyboard.press(Key.SHIFT);
        keyboard.press(Key.DIGIT_1);

        assertEquals(0x21, scan(0x09));
    }

    @Test
    void releasedKeysDisappear() {
        keyboard.press(Key.Q);
        keyboard.release(Key.Q);

        assertEquals(0, scan(0xFF));
    }

    @Test
    void ctrlIsOnlyVisibleWhileItsSwitchIsOn() {
        keyboard.press(Key.CONTROL);
        assertEquals(0, scan(0xFF));

        bus.read(0xC05F);
        assertEquals(0x01, scan(0x00));
    }
}
