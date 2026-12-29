package net.tilialacus.mpf2.app;

/** How sharp colour is drawn. */
enum ColourStyle {
    SHARP("Sharp Colour"),
    /** Colour in steps of two dots. */
    SOFT("Soft Colour"),
    /** Colour blurred sideways more than brightness, as on a television. */
    SMOOTH("Smooth Colour");

    final String label;

    ColourStyle(String label) {
        this.label = label;
    }
}
