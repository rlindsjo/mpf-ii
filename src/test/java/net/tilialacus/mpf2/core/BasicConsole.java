package net.tilialacus.mpf2.core;

/**
 * Pastes text into the booted ROM and collects what it sends to the screen, by
 * watching the ROM's character output routine.
 */
final class BasicConsole {

    private static final int CHARACTER_OUT = 0xFDED;
    /** Where the ROM loops while it waits for a key. */
    private static final int KEY_WAIT_START = 0xF022;
    private static final int KEY_WAIT_END = 0xF040;
    private static final long LIMIT = 600L * Mpf2Machine.CLOCK_HZ;

    final Mpf2Machine machine;
    private final StringBuilder output = new StringBuilder();
    private int previousPc;

    BasicConsole(SystemRom rom) {
        machine = new Mpf2Machine(rom);
        machine.run(2L * Mpf2Machine.CLOCK_HZ);
    }

    /**
     * Pastes the text and runs until the ROM waits for a key again with nothing
     * left to type. Returns everything printed, typed lines included.
     */
    String paste(String text) {
        output.setLength(0);
        PastedText.of(text.strip() + "\n").strokes().forEach(machine.typist()::type);
        for (long cycles = 0; cycles < LIMIT; cycles++) {
            machine.run(1);
            int pc = machine.cpu().pc();
            if (pc == CHARACTER_OUT && previousPc != CHARACTER_OUT) {
                char c = (char) (machine.cpu().a() & 0x7F);
                if (c == '\r' || c >= ' ') {
                    output.append(c == '\r' ? '\n' : c);
                }
            }
            previousPc = pc;
            if (!machine.typist().busy() && pc >= KEY_WAIT_START && pc <= KEY_WAIT_END) {
                return output.toString();
            }
        }
        throw new AssertionError("Still busy, after printing:\n" + output);
    }
}
