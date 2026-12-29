package net.tilialacus.mpf2.core;

/** The kind of television the machine drives. */
public enum TvStandard {

    /** Europe: 50 pictures a second. */
    PAL(312),
    /** America: 60 pictures a second. */
    NTSC(262);

    /** Including the lines below the picture, while the beam returns to the top. */
    final int lines;

    TvStandard(int lines) {
        this.lines = lines;
    }
}
