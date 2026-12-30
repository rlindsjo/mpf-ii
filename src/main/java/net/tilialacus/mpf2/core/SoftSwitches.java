package net.tilialacus.mpf2.core;

/**
 * The addressable latch at $C050-$C05F. Address bits 1-3 select a switch and
 * bit 0 is its new state, so any access to an even address clears a switch and
 * the following odd address sets it.
 */
public final class SoftSwitches {

    private static final int MONOCHROME = 0; // $C050/$C051
    private static final int PAGE_TWO = 2;   // $C054/$C055
    private static final int PRINTER_STROBE = 4; // $C058/$C059
    private static final int RAM_BANK = 5;   // $C05A/$C05B
    private static final int CTRL_READ = 7;  // $C05E/$C05F

    private int latch;

    void access(int address) {
        int bit = 1 << ((address >> 1) & 7);
        latch = (address & 1) != 0 ? latch | bit : latch & ~bit;
    }

    public void reset() {
        latch = 0;
    }

    public boolean monochrome() {
        return isSet(MONOCHROME);
    }

    /** True when the display shows the buffer at $A000 instead of $2000. */
    public boolean pageTwo() {
        return isSet(PAGE_TWO);
    }

    /** The printer's strobe line. */
    public boolean printerStrobe() {
        return isSet(PRINTER_STROBE);
    }

    /** True when $C100-$FFFF is RAM instead of ROM. */
    public boolean ramBank() {
        return isSet(RAM_BANK);
    }

    /** True when the Ctrl key shows up in keyboard reads. */
    public boolean ctrlReadEnabled() {
        return isSet(CTRL_READ);
    }

    private boolean isSet(int index) {
        return (latch & (1 << index)) != 0;
    }
}
