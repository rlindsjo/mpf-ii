package net.tilialacus.mpf2.app;

import net.tilialacus.mpf2.core.FileTape;
import net.tilialacus.mpf2.core.Mpf2Machine;
import net.tilialacus.mpf2.core.PastedText;
import net.tilialacus.mpf2.core.TapeContents.Kind;
import net.tilialacus.mpf2.core.TapeContents.Place;

/** Loads a chosen entry of a tape by typing what a user would. */
final class TapeLoader {

    /** Where BASIC keeps its program. Anything else saved by name is memory. */
    private static final int PROGRAM_START = 0x0801;

    private TapeLoader() {
    }

    static boolean canLoad(Place place) {
        return place.entry().kind() != Kind.DATA && place.entry().bytes() > 0;
    }

    /**
     * Winds the tape to the entry and types the commands, so the machine should
     * be at the BASIC prompt. The entry is not asked for by name: the ROM then
     * takes the next one, which is the chosen one even if others share its name.
     */
    static void load(Mpf2Machine machine, FileTape tape, Place place, boolean run) {
        if (!canLoad(place)) {
            throw new IllegalArgumentException("Only programs can be loaded");
        }
        tape.seek(place.block());
        // The first key after Reset is lost while the ROM starts, so give it one
        // that does nothing.
        PastedText.of("\n" + commands(place, run)).strokes().forEach(machine.typist()::type);
    }

    static String commands(Place place, boolean run) {
        if (place.entry().kind() == Kind.APPLE_BASIC) {
            return "LOAD A\n" + (run ? "RUN\n" : "");
        }
        if (place.address() == PROGRAM_START) {
            return "LOADT\n" + (run ? "RUN\n" : "");
        }
        // Memory, through the monitor, which is where it is then started from.
        int end = place.address() + place.entry().bytes() - 1;
        String load = "CALL -159\n%04X.%04XR\n".formatted(place.address(), end);
        return run ? load + "%04XG\n".formatted(place.address()) : load;
    }
}
